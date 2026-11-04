import { defHttp } from '/@/utils/http/axios';
import { useMessage } from '/@/hooks/web/useMessage';

const { createConfirm } = useMessage();

enum Api {
  list = '/base/wmsWarehouses/list',
  save = '/base/wmsWarehouses/add',
  edit = '/base/wmsWarehouses/edit',
  deleteOne = '/base/wmsWarehouses/delete',
  deleteBatch = '/base/wmsWarehouses/deleteBatch',
  queryById = '/base/wmsWarehouses/queryById',
  exportXls = '/base/wmsWarehouses/exportXls',
  importExcel = '/base/wmsWarehouses/importExcel',
}

/** 导出地址 */
export const getExportUrl = Api.exportXls;
/** 导入地址 */
export const getImportUrl = Api.importExcel;

/** 分页列表（返回 IPage，records/total） */
export const list = (params) => defHttp.get({ url: Api.list, params });

/** 详情 */
export const queryById = (params) => defHttp.get({ url: Api.queryById, params });

/** 保存或更新 */
export const saveOrUpdate = (params, isUpdate) => {
  const url = isUpdate ? Api.edit : Api.save;
  return defHttp.post({ url, params });
};

/** 删除单个 */
export const deleteOne = (params, handleSuccess) => {
  return defHttp.delete({ url: Api.deleteOne, params }, { joinParamsToUrl: true }).then(() => {
    handleSuccess();
  });
};

/** 批量删除 */
export const batchDelete = (params, handleSuccess) => {
  createConfirm({
    iconType: 'warning',
    title: '确认删除',
    content: '是否删除选中数据',
    okText: '确认',
    cancelText: '取消',
    onOk: () => {
      return defHttp.delete({ url: Api.deleteBatch, data: params }, { joinParamsToUrl: true }).then(() => {
        handleSuccess();
      });
    },
  });
};
