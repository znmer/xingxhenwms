import { defHttp } from '/@/utils/http/axios';

enum Api {
  list = '/base/wmsStorageZones/list',
  listByWarehouseId = '/base/wmsStorageZones/listByWarehouseId',
  save = '/base/wmsStorageZones/add',
  edit = '/base/wmsStorageZones/edit',
  deleteOne = '/base/wmsStorageZones/delete',
  deleteBatch = '/base/wmsStorageZones/deleteBatch',
  queryById = '/base/wmsStorageZones/queryById',
  exportXls = '/base/wmsStorageZones/exportXls',
  importExcel = '/base/wmsStorageZones/importExcel',
}

export const getExportUrl = Api.exportXls;
export const getImportUrl = Api.importExcel;

/** 分页列表 */
export const list = (params) => defHttp.get({ url: Api.list, params });

/** 按仓库取库区（下拉用，返回数组） */
export const listByWarehouseId = (params) => defHttp.get({ url: Api.listByWarehouseId, params });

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
