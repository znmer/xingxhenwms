import { BasicColumn, FormSchema } from '/@/components/Table';

/** 列表列 */
export const columns: BasicColumn[] = [
  { title: '状态', align: 'center', dataIndex: 'status_dictText', width: 100 },
  { title: '品牌名称', align: 'center', dataIndex: 'name' },
  { title: '品牌logo', align: 'center', dataIndex: 'logo' },
  { title: '创建时间', align: 'center', dataIndex: 'createTime', width: 160 },
];

/** 查询条件 */
export const searchFormSchema: FormSchema[] = [
  { label: '品牌名称', field: 'name', component: 'Input', colProps: { span: 6 } },
  { label: '品牌logo', field: 'logo', component: 'Input', colProps: { span: 6 } },
];

/** 新增/编辑表单 */
export const formSchema: FormSchema[] = [
  {
    label: '品牌名称',
    field: 'name',
    component: 'Input',
    required: true,
    colProps: { span: 12 },
  },
  {
    label: '品牌logo',
    field: 'logo',
    component: 'Input',
    
    colProps: { span: 12 },
  },
  {
    label: '状态',
    field: 'status',
    component: 'JDictSelectTag',
    componentProps: { dictCode: 'wms_status' },
    required: true,
    colProps: { span: 12 },
  },
];
