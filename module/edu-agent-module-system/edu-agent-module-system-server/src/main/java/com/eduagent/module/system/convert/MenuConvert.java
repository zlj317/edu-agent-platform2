package com.eduagent.module.system.convert;

import com.eduagent.module.system.controller.admin.vo.MenuRespVO;
import com.eduagent.module.system.dal.dataobject.MenuDO;

import java.util.List;

/**
 * 菜单对象转换器：DO → VO（手写转换，字段名与旧版 JSON 保持一致）。
 */
public final class MenuConvert {

    /**
     * 私有构造函数，禁止实例化（纯静态工具类）。
     */
    private MenuConvert() {
    }

    /**
     * 把菜单 DO 转换为菜单视图。
     *
     * @param menu 菜单 DO
     * @return 菜单视图
     */
    public static MenuRespVO toResp(MenuDO menu) {
        return new MenuRespVO(menu.getName(), menu.getPath(), menu.getTitle(), menu.getIcon(), menu.getMenuGroup());
    }

    /**
     * 批量转换菜单列表，保持传入顺序。
     *
     * @param menus 菜单 DO 列表
     * @return 菜单视图列表
     */
    public static List<MenuRespVO> toRespList(List<MenuDO> menus) {
        return menus.stream().map(MenuConvert::toResp).toList();
    }
}
