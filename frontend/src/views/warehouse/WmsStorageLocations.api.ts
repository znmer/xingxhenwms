import { defHttp } from '/@/utils/http/axios';

enum Api {
  list = '/base/wmsStorageLocations/list',
  listByPickType = '/base/wmsStorageLocations/listByPickType',
  save = '/base/wmsStorageLocations/add',
  edit = '/base/wmsStorageLocations/edit',
  deleteOne = '/base/wmsStorageLocations/delete',
  deleteBatch = '/base/wmsStorageLocations/deleteBatch',
  queryById = '/base/wmsStorageLocations/queryById',
  exportXls = '/base/wmsStorageLocations/exportXls',
  importExcel = '/base/wmsStorageLocations/importExcel',
}

export const getExportUrl = Api.exportXls;
export const getImportUrl = Api.importExcel;

/** 分页列表 */
export const list = (params) => defHttp.get({ url: Api.list, params });

/**
 * 拣选位下拉：上架/拣货页面的储位选择器用
 * 入参 { warehouseId }，返回数组（按巷道-排-层排序）
 */
export const listByPickType = (params) => defHttp.get({ url: Api.listByPickType, params });

export const queryById = (params) => defHttp.get({ url: Api.queryById, params });

export const saveOrUpdate = (params, isUpdate) => {
  const url = isUpdate ? Api.edit : Api.save;
  return defHttp.post({ url, params });
};

export const deleteOne = (params, handleSuccess) => {
  return defHttp.delete({ url: Api.deleteOne, params }, { joinParamsToUrl: true }).then(() => {
    handleSuccess();
  });
};

export const batchDelete = (params, handleSuccess) => {
  return defHttp.delete({ url: Api.deleteBatch, data: params }, { joinParamsToUrl: true }).then(() => {
    handleSuccess();
  });
};
