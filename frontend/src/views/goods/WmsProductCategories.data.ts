import { BasicColumn, FormSchema } from '/@/components/Table';

/** 列表列 */
export const columns: BasicColumn[] = [
  { title: '类别名称', align: 'center', dataIndex: 'categoryName' },
  { title: '状态', align: 'center', dataIndex: 'status_dictText', width: 100 },
  { title: '节点编码', align: 'center', dataIndex: 'categoryCode' },
  { title: '父节点', align: 'center', dataIndex: 'parentId' },
  { title: '是否有子节点', align: 'center', dataIndex: 'hasChild' },
  { title: '创建时间', align: 'center', dataIndex: 'createTime', width: 160 },
];

/** 查询条件 */
export const searchFormSchema: FormSchema[] = [
  { label: '类别名称', field: 'categoryName', component: 'Input', colProps: { span: 6 } },
  { label: '父节点', field: 'parentId', component: 'Input', colProps: { span: 6 } },
];

/** 新增/编辑表单 */
export const formSchema: FormSchema[] = [
  {
    label: '类别名称',
    field: 'categoryName',
    component: 'Input',
    required: true,
    colProps: { span: 12 },
  },
  {
    label: '父节点',
    field: 'parentId',
    component: 'Input',
    required: true,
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
  {
    label: '是否有子节点',
    field: 'hasChild',
    component: 'Input',
    
    colProps: { span: 12 },
  },
  {
    label: '节点编码',
    field: 'categoryCode',
    component: 'Input',
    required: true,
    colProps: { span: 12 },
  },
];
