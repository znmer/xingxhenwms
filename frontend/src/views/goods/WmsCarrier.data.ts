import { BasicColumn, FormSchema } from '/@/components/Table';

/** 列表列 */
export const columns: BasicColumn[] = [
  { title: '承运商编码', align: 'center', dataIndex: 'carrierCode' },
  { title: '承运商名称', align: 'center', dataIndex: 'carrierName' },
  { title: '邮政编码', align: 'center', dataIndex: 'postalCode' },
  { title: '开户行', align: 'center', dataIndex: 'bankName' },
  { title: '状态', align: 'center', dataIndex: 'status_dictText', width: 100 },
  { title: '类型', align: 'center', dataIndex: 'carrierType' },
  { title: '联系人', align: 'center', dataIndex: 'contactPerson' },
  { title: '联系电话', align: 'center', dataIndex: 'contactPhone' },
  { title: '创建时间', align: 'center', dataIndex: 'createTime', width: 160 },
];

/** 查询条件 */
export const searchFormSchema: FormSchema[] = [
  { label: '承运商编码', field: 'carrierCode', component: 'Input', colProps: { span: 6 } },
  { label: '承运商名称', field: 'carrierName', component: 'Input', colProps: { span: 6 } },
];

/** 新增/编辑表单 */
export const formSchema: FormSchema[] = [
  {
    label: '承运商编码',
    field: 'carrierCode',
    component: 'Input',
    required: true,
    colProps: { span: 12 },
  },
  {
    label: '承运商名称',
    field: 'carrierName',
    component: 'Input',
    required: true,
    colProps: { span: 12 },
  },
  {
    label: '类型',
    field: 'carrierType',
    component: 'Input',
    
    colProps: { span: 12 },
  },
  {
    label: '联系人',
    field: 'contactPerson',
    component: 'Input',
    
    colProps: { span: 12 },
  },
  {
    label: '联系电话',
    field: 'contactPhone',
    component: 'Input',
    
    colProps: { span: 12 },
  },
  {
    label: '邮箱',
    field: 'contactEmail',
    component: 'Input',
    
    colProps: { span: 12 },
  },
  {
    label: '地址',
    field: 'address',
    component: 'Input',
    
    colProps: { span: 12 },
  },
  {
    label: '国家',
    field: 'country',
    component: 'Input',
    
    colProps: { span: 12 },
  },
  {
    label: '省',
    field: 'province',
    component: 'Input',
    
    colProps: { span: 12 },
  },
  {
    label: '市',
    field: 'city',
    component: 'Input',
    
    colProps: { span: 12 },
  },
  {
    label: '邮政编码',
    field: 'postalCode',
    component: 'Input',
    
    colProps: { span: 12 },
  },
  {
    label: '税号',
    field: 'taxId',
    component: 'Input',
    
    colProps: { span: 12 },
  },
];
