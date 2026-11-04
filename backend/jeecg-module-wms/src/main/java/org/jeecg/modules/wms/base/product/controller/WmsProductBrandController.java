package org.jeecg.modules.wms.base.product.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.jeecg.common.system.base.controller.JeecgController;
import org.jeecg.common.system.query.QueryGenerator;
import org.jeecg.modules.wms.base.product.entity.WmsProductBrand;
import org.jeecg.modules.wms.base.product.service.IWmsProductBrandService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;

/**
 * @Description: 商品品牌
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Slf4j
@RestController
@RequestMapping("/goods/wmsProductBrand")
public class WmsProductBrandController extends JeecgController<WmsProductBrand, IWmsProductBrandService> {

    /**
     * 分页列表查询
     */
    @AutoLog(value = "商品品牌-分页列表查询")
    @GetMapping(value = "/list")
    public Result<IPage<WmsProductBrand>> queryPageList(WmsProductBrand wmsProductBrand,
                                                 @RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
                                                 @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize,
                                                 HttpServletRequest req) {
        QueryWrapper<WmsProductBrand> queryWrapper = QueryGenerator.initQueryWrapper(wmsProductBrand, req.getParameterMap());
        Page<WmsProductBrand> page = new Page<>(pageNo, pageSize);
        return Result.OK(service.queryPage(page, queryWrapper));
    }

    /**
     * 添加
     */
    @AutoLog(value = "商品品牌-添加")
    @PostMapping(value = "/add")
    public Result<WmsProductBrand> add(@RequestBody WmsProductBrand wmsProductBrand) {
        service.save(wmsProductBrand);
        return Result.OK("添加成功！", wmsProductBrand);
    }

    /**
     * 编辑
     */
    @AutoLog(value = "商品品牌-编辑")
    @RequestMapping(value = "/edit", method = {RequestMethod.PUT, RequestMethod.POST})
    public Result<WmsProductBrand> edit(@RequestBody WmsProductBrand wmsProductBrand) {
        service.updateById(wmsProductBrand);
        return Result.OK("编辑成功!", wmsProductBrand);
    }

    /**
     * 通过id删除
     */
    @AutoLog(value = "商品品牌-通过id删除")
    @DeleteMapping(value = "/delete")
    public Result<String> delete(@RequestParam(name = "id", required = true) String id) {
        service.removeById(id);
        return Result.OK("删除成功!");
    }

    /**
     * 批量删除
     */
    @AutoLog(value = "商品品牌-批量删除")
    @DeleteMapping(value = "/deleteBatch")
    public Result<String> deleteBatch(@RequestParam(name = "ids", required = true) String ids) {
        this.service.removeByIds(Arrays.asList(ids.split(",")));
        return Result.OK("批量删除成功!");
    }

    /**
     * 通过id查询
     */
    @GetMapping(value = "/queryById")
    public Result<WmsProductBrand> queryById(@RequestParam(name = "id", required = true) String id) {
        WmsProductBrand wmsProductBrand = service.getById(id);
        if (wmsProductBrand == null) {
            return Result.error("未找到对应数据");
        }
        return Result.OK(wmsProductBrand);
    }

    /**
     * 导出excel
     */
    @RequestMapping(value = "/exportXls")
    public ModelAndView exportXls(HttpServletRequest request, WmsProductBrand wmsProductBrand) {
        return super.exportXls(request, wmsProductBrand, WmsProductBrand.class, "商品品牌");
    }

    /**
     * 导入excel
     */
    @RequestMapping(value = "/importExcel", method = RequestMethod.POST)
    public Result<?> importExcel(HttpServletRequest request, HttpServletResponse response) {
        return super.importExcel(request, response, WmsProductBrand.class);
    }
}
