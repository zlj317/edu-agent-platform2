package com.eduagent.module.system.convert;

import com.eduagent.module.system.controller.admin.vo.UserRespVO;
import com.eduagent.module.system.dal.dataobject.TenantDO;
import com.eduagent.module.system.dal.dataobject.UserDO;

/**
 * 用户对象转换器：DO → VO（手写转换，字段名与旧版 JSON 保持一致）。
 */
public final class UserConvert {

    /**
     * 私有构造函数，禁止实例化（纯静态工具类）。
     */
    private UserConvert() {
    }

    /**
     * 转换为登录 / me 接口使用的用户视图，并补充租户简称与套餐。
     *
     * @param user   用户 DO
     * @param tenant 所属租户，可为 null
     * @return 脱敏用户视图（不含密码）
     */
    public static UserRespVO toView(UserDO user, TenantDO tenant) {
        // 租户信息缺失时不输出 tenantShortName / plan（VO 上标注了 NON_NULL 自动省略）
        String tenantShortName = tenant == null ? null : tenant.getShortName();
        String plan = tenant == null ? null : tenant.getPlan();
        return new UserRespVO(user.getId(), user.getUsername(), user.getName(), user.getRole(),
                user.getRoleName(), user.getTenantId(), user.getTenantName(), user.getOrg(),
                user.getAvatar(), user.getEmail(), user.getPhone(), user.getStatus(),
                tenantShortName, plan, null, null);
    }

    /**
     * 转换为用户列表项，并按旧版规则补充演示用的最近登录时间与登录次数。
     *
     * @param user 用户 DO
     * @return 用户列表项（不含租户扩展字段与密码）
     */
    public static UserRespVO toListItem(UserDO user) {
        int hash = user.getId().hashCode();
        // 与旧版完全一致的演示算法：小时取 8~17，分钟取 20~28
        String lastLoginAt = "2026-11-28 " + (8 + hash % 10) + ":2" + Math.abs(hash % 9);
        int loginCount30d = 20 + Math.abs(hash % 60);
        return new UserRespVO(user.getId(), user.getUsername(), user.getName(), user.getRole(),
                user.getRoleName(), user.getTenantId(), user.getTenantName(), user.getOrg(),
                user.getAvatar(), user.getEmail(), user.getPhone(), user.getStatus(),
                null, null, lastLoginAt, loginCount30d);
    }
}
