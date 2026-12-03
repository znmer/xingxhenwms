"""WMS REST 客户端（动作通道）。

为什么不所有事都走数据库：
    写操作（登记缺货、创建补货任务）必须走 WMS 自己的接口，
    这样状态机校验、事务、库存流水、审计日志都还是 WMS 的，AI 层不能绕过业务规则。

登录方式沿用仓库里 smoke 脚本的做法：取验证码 → 从 Redis 读验证码 → 登录拿 token。
生产环境应该换成服务账号 + 不走验证码的登录入口，这里为了能跑通演示先这样。
"""

from __future__ import annotations

import hashlib
import json
import socket
import threading
import time
import urllib.error
import urllib.parse
import urllib.request
from dataclasses import dataclass
from typing import Any

from app.config import settings


class WmsError(RuntimeError):
    pass


def _redis_cmd(*args: str) -> str:
    payload = f"*{len(args)}\r\n"
    for a in args:
        b = a.encode("utf-8")
        payload += f"${len(b)}\r\n{a}\r\n"
    with socket.create_connection((settings.redis_host, settings.redis_port), timeout=5) as s:
        s.sendall(payload.encode("utf-8"))
        return s.recv(65536).decode("utf-8", "ignore")


def _read_captcha(prefix: str) -> str | None:
    raw = _redis_cmd("KEYS", prefix + "*")
    for line in raw.split("\r\n"):
        if line.startswith(prefix):
            return line[len(prefix) :]
    return None


@dataclass
class WmsSession:
    token: str
    created_at: float


class WmsClient:
    def __init__(self):
        self._lock = threading.Lock()
        self._session: WmsSession | None = None

    # ---------------- 底层 ----------------
    def _call(
        self,
        method: str,
        path: str,
        params: dict | None = None,
        body: dict | None = None,
        timeout: int = 15,
    ) -> dict:
        if self._session is None:
            self.login()
        url = settings.wms_base_url.rstrip("/") + path
        if params:
            url += "?" + urllib.parse.urlencode(params)
        data = json.dumps(body).encode("utf-8") if body is not None else None
        req = urllib.request.Request(url, data=data, method=method)
        req.add_header("Content-Type", "application/json")
        req.add_header("X-Access-Token", self._session.token)
        try:
            with urllib.request.urlopen(req, timeout=timeout) as resp:
                return json.loads(resp.read().decode("utf-8"))
        except urllib.error.HTTPError as e:
            detail = e.read().decode("utf-8", "ignore")[:300]
            raise WmsError(f"HTTP {e.code}: {detail}") from e
        except Exception as e:
            raise WmsError(str(e)) from e

    def login(self, force: bool = False) -> str:
        with self._lock:
            if self._session and not force and time.time() - self._session.created_at < 1800:
                return self._session.token
            check_key = str(int(time.time() * 1000))
            self._call_raw("GET", f"/sys/randomImage/{check_key}")
            prefix = hashlib.md5(
                (check_key + settings.wms_signature_secret).encode("utf-8")
            ).hexdigest()
            captcha = _read_captcha(prefix)
            if not captcha:
                raise WmsError("无法从 Redis 读取验证码（确认 Redis 已启动且与后端同一实例）")
            resp = self._call_raw(
                "POST",
                "/sys/login",
                body={
                    "username": settings.wms_user,
                    "password": settings.wms_password,
                    "captcha": captcha,
                    "checkKey": check_key,
                },
            )
            token = (resp.get("result") or {}).get("token")
            if not token:
                raise WmsError(f"登录失败：{resp.get('message')}")
            self._session = WmsSession(token=token, created_at=time.time())
            return token

    def _call_raw(self, method: str, path: str, body: dict | None = None) -> dict:
        url = settings.wms_base_url.rstrip("/") + path
        data = json.dumps(body).encode("utf-8") if body is not None else None
        req = urllib.request.Request(url, data=data, method=method)
        req.add_header("Content-Type", "application/json")
        with urllib.request.urlopen(req, timeout=15) as resp:
            return json.loads(resp.read().decode("utf-8"))

    # ---------------- 业务动作 ----------------
    def add_shortage(self, payload: dict) -> dict:
        """登记缺货（POST /wave/wmsShortageRegistration/add）。"""
        return self._check(self._call("POST", "/wave/wmsShortageRegistration/add", body=payload))

    def add_task(self, payload: dict) -> dict:
        """创建作业任务（POST /wmstask/wmsTasks/add），用于生成补货任务。"""
        return self._check(self._call("POST", "/wmstask/wmsTasks/add", body=payload))

    def list_out_orders(self, page_size: int = 5) -> dict:
        return self._check(
            self._call("GET", "/outorder/wmsOutOrders/list", {"pageNo": 1, "pageSize": page_size})
        )

    @staticmethod
    def _check(resp: dict) -> dict:
        if not resp.get("success"):
            raise WmsError(resp.get("message") or "WMS 接口返回失败")
        return resp.get("result") or {}

    def health(self) -> dict[str, Any]:
        try:
            token = self.login()
            return {"ok": True, "token_preview": token[:8] + "…"}
        except Exception as e:
            return {"ok": False, "error": str(e)}


_client: WmsClient | None = None


def get_client() -> WmsClient:
    global _client
    if _client is None:
        _client = WmsClient()
    return _client
