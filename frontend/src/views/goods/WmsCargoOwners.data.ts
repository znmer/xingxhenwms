import { BasicColumn, FormSchema } from '/@/components/Table';

/** 列表列 */
export const columns: BasicColumn[] = [
  { title: '货主编码', align: 'center', dataIndex: 'ownerCode' },
  { title: '货主名称', align: 'center', dataIndex: 'ownerName' },
  { title: '邮编', align: 'center', dataIndex: 'postalCode' },
  { title: '状态', align: 'center', dataIndex: 'status_dictText', width: 100 },
  { title: '国家', align: 'center', dataIndex: 'country' },
  { title: '城市', align: 'center', dataIndex: 'city' },
  { title: '地址', align: 'center', dataIndex: 'address' },
  { title: '邮箱', align: 'center', dataIndex: 'email' },
  { title: '创建时间', align: 'center', dataIndex: 'createTime', width: 160 },
];

/** 查询条件 */
export const searchFormSchema: FormSchema[] = [
  { label: '货主编码', field: 'ownerCode', component: 'Input', colProps: { span: 6 } },
  { label: '货主名称', field: 'ownerName', component: 'Input', colProps: { span: 6 } },
];

/** 新增/编辑表单 */
export const formSchema: FormSchema[] = [
  {
    label: '货主编码',
    field: 'ownerCode',
    component: 'Input',
    
    colProps: { span: 12 },
  },
  {
    label: '货主名称',
    field: 'ownerName',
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
    label: '城市',
    field: 'city',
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
    label: '邮编',
    field: 'postalCode',
    component: 'Input',
    
    colProps: { span: 12 },
  },
  {
    label: '邮箱',
    field: 'email',
    component: 'Input',
    
    colProps: { span: 12 },
  },
  {
    label: '电话',
    field: 'phone',
    component: 'Input',
    
    colProps: { span: 12 },
  },
  {
    label: '法人代表',
    field: 'legalPerson',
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
    label: '联系人电话',
    field: 'contactPhone',
    component: 'Input',
    
    colProps: { span: 12 },
  },
  {
    label: '许可证号码',
    field: 'licenseNumber',
    component: 'Input',
    
    colProps: { span: 12 },
  },
];
