"""模型调用层：统一 OpenAI 兼容客户端 + 嵌入 + 重排。

为什么不直接用 langchain：这里只有三件事——chat、embed、rerank，
自己封一层比引一个大依赖更容易控超时、控重试、把耗时埋点打准。
"""

from __future__ import annotations

import json
import time
from dataclasses import dataclass, field
from typing import Any

import httpx
from openai import OpenAI

from app.config import settings


@dataclass
class LLMResult:
    text: str
    model: str
    latency_ms: int
    usage: dict[str, Any] = field(default_factory=dict)
    raw: str = ""


class ChatClient:
    def __init__(self, base_url: str, api_key: str, model: str, timeout: float = 60.0):
        self.model = model
        self._key = api_key
        self._client = OpenAI(base_url=base_url, api_key=api_key or "missing", timeout=timeout)

    @property
    def available(self) -> bool:
        return bool(self._key)

    def complete(
        self,
        system: str,
        user: str,
        temperature: float = 0.0,
        max_tokens: int = 1500,
        json_mode: bool = False,
        retries: int = 2,
    ) -> LLMResult:
        if not self.available:
            raise RuntimeError("未配置模型 API Key")
        last_err: Exception | None = None
        for attempt in range(retries + 1):
            started = time.perf_counter()
            try:
                kwargs: dict[str, Any] = {
                    "model": self.model,
                    "messages": [
                        {"role": "system", "content": system},
                        {"role": "user", "content": user},
                    ],
                    "temperature": temperature,
                    "max_tokens": max_tokens,
                }
                if json_mode:
                    kwargs["response_format"] = {"type": "json_object"}
                resp = self._client.chat.completions.create(**kwargs)
                text = resp.choices[0].message.content or ""
                usage = resp.usage.model_dump() if resp.usage else {}
                return LLMResult(
                    text=text,
                    model=self.model,
                    latency_ms=int((time.perf_counter() - started) * 1000),
                    usage=usage,
                )
            except Exception as e:  # 网络/限流
                last_err = e
                if attempt < retries:
                    time.sleep(0.8 * (attempt + 1))
        raise RuntimeError(f"模型调用失败: {last_err}")


class Embedder:
    """嵌入客户端，带兜底：主 provider 挂了自动换备用，而不是整条链路挂掉。

    这次踩的坑：DashScope 账号欠费后返回 400，"RAG 全挂"看起来像代码 BUG，
    实际是外部依赖失效。所以配置必须能热切，且失败要能看出来是"谁挂了"。
    """

    def __init__(self):
        self.model = settings.embed_model
        self.dim = settings.embed_dim
        self._key = settings.embed_api_key
        self._url = settings.embed_base_url.rstrip("/") + "/embeddings"
        self._fallback = None
        if settings.embed_fallback_api_key:
            self._fallback = {
                "url": settings.embed_fallback_base_url.rstrip("/") + "/embeddings",
                "key": settings.embed_fallback_api_key,
                "model": settings.embed_fallback_model,
            }

    @property
    def available(self) -> bool:
        return bool(self._key)

    def embed(self, texts: list[str]) -> list[list[float]]:
        if not self.available:
            raise RuntimeError("未配置嵌入模型 API Key")
        out: list[list[float]] = []
        for i in range(0, len(texts), 10):
            batch = texts[i : i + 10]
            vecs = self._embed_batch(batch)
            out.extend(vecs)
        return out

    def _embed_batch(self, batch: list[str]) -> list[list[float]]:
        targets = [{"url": self._url, "key": self._key, "model": self.model}]
        if self._fallback:
            targets.append(self._fallback)
        last_err = None
        for tgt in targets:
            for attempt in range(2):
                try:
                    r = httpx.post(
                        tgt["url"],
                        headers={"Authorization": f"Bearer {tgt['key']}"},
                        json={"model": tgt["model"], "input": batch, "dimensions": self.dim},
                        timeout=60.0,
                    )
                    r.raise_for_status()
                    data = r.json()["data"]
                    data.sort(key=lambda d: d.get("index", 0))
                    return [d["embedding"] for d in data]
                except Exception as e:
                    last_err = e
                    time.sleep(0.5)
        raise RuntimeError(f"嵌入失败（主备均不可用）：{last_err}")


class Reranker:
    """重排。只负责"排序"，不负责"判定是否相关"。

    为什么不让它兜底置信度：不同供应商的量纲完全不一样。
    DashScope gte-rerank 给 0~1 概率（0.82 = 很相关），
    智谱 rerank 给的是 logits（20.0 / 12.3 / 7.3，全挤在高位），
    同一句无关文档也能拿 0.999。拿它跟固定阈值比，等于阈值形同虚设。
    所以：相关性门控交给嵌入余弦（跨供应商可比），重排只调顺序。
    """

    def __init__(self):
        self.model = settings.rerank_model
        self._key = settings.rerank_api_key or settings.embed_api_key
        self._url = settings.rerank_api_url
        self._style = settings.rerank_style

    @property
    def available(self) -> bool:
        return bool(self._key)

    def rerank(self, query: str, docs: list[str], top_n: int = 5) -> list[tuple[int, float]] | None:
        """返回 [(原下标, 原始分)]。**不可用时返回 None**，由调用方用融合分兜底。

        这里刻意不返回伪造分数：以前返回 "1.0, 0.99, 0.98"，
        会让下游阈值判断误以为"高置信"，把拒答逻辑变成摆设。
        """
        if not self.available or not docs:
            return None
        try:
            if self._style == "zhipu":
                body = {
                    "model": self.model,
                    "query": query,
                    "documents": docs,
                    "top_n": top_n,
                    "return_documents": False,
                    "return_raw_scores": True,  # 要 logits，不要那个全 0.999 的压缩分
                }
            else:
                body = {
                    "model": self.model,
                    "input": {"query": query, "documents": docs},
                    "parameters": {"top_n": top_n, "return_documents": False},
                }
            r = httpx.post(
                self._url,
                headers={"Authorization": f"Bearer {self._key}", "Content-Type": "application/json"},
                json=body,
                timeout=30.0,
            )
            r.raise_for_status()
            data = r.json()
            results = data.get("results") or (data.get("output") or {}).get("results") or []
            if not results:
                return None
            return [(int(x["index"]), float(x["relevance_score"])) for x in results]
        except Exception:
            return None


# ---- 单例 ----
_sql_client: ChatClient | None = None
_chat_client: ChatClient | None = None
_embedder: Embedder | None = None
_reranker: Reranker | None = None


def sql_llm() -> ChatClient:
    global _sql_client
    if _sql_client is None:
        _sql_client = ChatClient(
            settings.sql_llm_base_url, settings.sql_llm_api_key, settings.sql_llm_model
        )
    return _sql_client


def chat_llm() -> ChatClient:
    global _chat_client
    if _chat_client is None:
        _chat_client = ChatClient(
            settings.chat_llm_base_url, settings.chat_llm_api_key, settings.chat_llm_model
        )
    return _chat_client


def embedder() -> Embedder:
    global _embedder
    if _embedder is None:
        _embedder = Embedder()
    return _embedder


def reranker() -> Reranker:
    global _reranker
    if _reranker is None:
        _reranker = Reranker()
    return _reranker


def parse_json_block(text: str) -> dict:
    """模型有时会包 ```json 或前后带废话，容错解析。"""
    t = text.strip()
    if t.startswith("```"):
        t = t.split("```")[1] if "```" in t[3:] else t.lstrip("`")
        t = t.removeprefix("json").strip()
    try:
        return json.loads(t)
    except json.JSONDecodeError:
        start, end = t.find("{"), t.rfind("}")
        if 0 <= start < end:
            return json.loads(t[start : end + 1])
        raise
