package org.jeecg.modules.wms.common;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.reflection.MetaObject;
import org.apache.shiro.SecurityUtils;
import org.jeecg.common.system.vo.LoginUser;
import org.springframework.stereotype.Component;

import java.util.Date;

/**
 * @Description: WMS 审计字段自动填充
 *
 * 所有 wms_* 实体的 create_by/create_time/update_by/update_time 由 MyBatis-Plus
 * 在 insert/update 时统一回填，业务代码不再手写 setCreateTime(new Date())。
 * 与实体上的 @TableField(fill = ...) 配合生效（由 tools/wms-codegen 生成）。
 *
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Slf4j
@Component
public class WmsMetaObjectHandler implements MetaObjectHandler {

    private static final String SYSTEM_OPERATOR = "system";

    @Override
    public void insertFill(MetaObject metaObject) {
        String operator = currentOperator();
        Date now = new Date();
        this.strictInsertFill(metaObject, "createBy", String.class, operator);
        this.strictInsertFill(metaObject, "createTime", Date.class, now);
        this.strictInsertFill(metaObject, "updateBy", String.class, operator);
        this.strictInsertFill(metaObject, "updateTime", Date.class, now);
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        this.strictUpdateFill(metaObject, "updateBy", String.class, currentOperator());
        this.strictUpdateFill(metaObject, "updateTime", Date.class, new Date());
    }

    /**
     * 定时任务 / 内部调用等无登录态场景退化为 system，避免 NPE。
     */
    private String currentOperator() {
        try {
            Object principal = SecurityUtils.getSubject().getPrincipal();
            if (principal instanceof LoginUser) {
                String username = ((LoginUser) principal).getUsername();
                if (username != null && !username.isEmpty()) {
                    return username;
                }
            }
        } catch (Exception e) {
            log.debug("获取登录用户失败，审计字段退化为 system: {}", e.getMessage());
        }
        return SYSTEM_OPERATOR;
    }
}
