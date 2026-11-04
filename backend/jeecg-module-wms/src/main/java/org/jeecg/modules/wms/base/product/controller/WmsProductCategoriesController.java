package org.jeecg.modules.wms.base.product.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.jeecg.common.system.base.controller.JeecgController;
import org.jeecg.common.system.query.QueryGenerator;
import org.jeecg.modules.wms.base.product.entity.WmsProductCategories;
import org.jeecg.modules.wms.base.product.service.IWmsProductCategoriesService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;

/**
 * @Description: 商品分类
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Slf4j
@RestController
@RequestMapping("/goods/wmsProductCategories")
public class WmsProductCategoriesController extends JeecgController<WmsProductCategories, IWmsProductCategoriesService> {

    /**
     * 分页列表查询
     */
    @AutoLog(value = "商品分类-分页列表查询")
    @GetMapping(value = "/list")
    public Result<IPage<WmsProductCategories>> queryPageList(WmsProductCategories wmsProductCategories,
                                                 @RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
                                                 @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize,
                                                 HttpServletRequest req) {
        QueryWrapper<WmsProductCategories> queryWrapper = QueryGenerator.initQueryWrapper(wmsProductCategories, req.getParameterMap());
        Page<WmsProductCategories> page = new Page<>(pageNo, pageSize);
        return Result.OK(service.queryPage(page, queryWrapper));
    }

    /**
     * 添加
     */
    @AutoLog(value = "商品分类-添加")
    @PostMapping(value = "/add")
    public Result<WmsProductCategories> add(@RequestBody WmsProductCategories wmsProductCategories) {
        service.save(wmsProductCategories);
        return Result.OK("添加成功！", wmsProductCategories);
    }

    /**
     * 编辑
     */
    @AutoLog(value = "商品分类-编辑")
    @RequestMapping(value = "/edit", method = {RequestMethod.PUT, RequestMethod.POST})
    public Result<WmsProductCategories> edit(@RequestBody WmsProductCategories wmsProductCategories) {
        service.updateById(wmsProductCategories);
        return Result.OK("编辑成功!", wmsProductCategories);
    }

    /**
     * 通过id删除
     */
    @AutoLog(value = "商品分类-通过id删除")
    @DeleteMapping(value = "/delete")
    public Result<String> delete(@RequestParam(name = "id", required = true) String id) {
        service.removeById(id);
        return Result.OK("删除成功!");
    }

    /**
     * 批量删除
     */
    @AutoLog(value = "商品分类-批量删除")
    @DeleteMapping(value = "/deleteBatch")
    public Result<String> deleteBatch(@RequestParam(name = "ids", required = true) String ids) {
        this.service.removeByIds(Arrays.asList(ids.split(",")));
        return Result.OK("批量删除成功!");
    }

    /**
     * 通过id查询
     */
    @GetMapping(value = "/queryById")
    public Result<WmsProductCategories> queryById(@RequestParam(name = "id", required = true) String id) {
        WmsProductCategories wmsProductCategories = service.getById(id);
        if (wmsProductCategories == null) {
            return Result.error("未找到对应数据");
        }
        return Result.OK(wmsProductCategories);
    }

    /**
     * 导出excel
     */
    @RequestMapping(value = "/exportXls")
    public ModelAndView exportXls(HttpServletRequest request, WmsProductCategories wmsProductCategories) {
        return super.exportXls(request, wmsProductCategories, WmsProductCategories.class, "商品分类");
    }

    /**
     * 导入excel
     */
    @RequestMapping(value = "/importExcel", method = RequestMethod.POST)
    public Result<?> importExcel(HttpServletRequest request, HttpServletResponse response) {
        return super.importExcel(request, response, WmsProductCategories.class);
    }
}
