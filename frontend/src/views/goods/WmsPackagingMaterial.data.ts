import { BasicColumn, FormSchema } from '/@/components/Table';

/** 列表列 */
export const columns: BasicColumn[] = [
  { title: '编号', align: 'center', dataIndex: 'materialCode' },
  { title: '包材名称', align: 'center', dataIndex: 'materialName' },
  { title: '状态', align: 'center', dataIndex: 'status_dictText', width: 100 },
  { title: '包材类型', align: 'center', dataIndex: 'materialType_dictText', width: 100 },
  { title: '货主id', align: 'center', dataIndex: 'ownerId' },
  { title: '长', align: 'center', dataIndex: 'length' },
  { title: '宽', align: 'center', dataIndex: 'width' },
  { title: '高', align: 'center', dataIndex: 'height' },
  { title: '创建时间', align: 'center', dataIndex: 'createTime', width: 160 },
];

/** 查询条件 */
export const searchFormSchema: FormSchema[] = [
  { label: '编号', field: 'materialCode', component: 'Input', colProps: { span: 6 } },
  { label: '包材类型', field: 'materialType', component: 'JDictSelectTag', componentProps: { dictCode: 'material_type' }, colProps: { span: 6 } },
];

/** 新增/编辑表单 */
export const formSchema: FormSchema[] = [
  {
    label: '编号',
    field: 'materialCode',
    component: 'Input',
    
    colProps: { span: 12 },
  },
  {
    label: '包材类型',
    field: 'materialType',
    component: 'JDictSelectTag',
    componentProps: { dictCode: 'material_type' },
    
    colProps: { span: 12 },
  },
  {
    label: '包材名称',
    field: 'materialName',
    component: 'Input',
    
    colProps: { span: 12 },
  },
  {
    label: '货主id',
    field: 'ownerId',
    component: 'Input',
    
    colProps: { span: 12 },
  },
  {
    label: '长',
    field: 'length',
    component: 'InputNumber',
    
    colProps: { span: 12 },
  },
  {
    label: '宽',
    field: 'width',
    component: 'InputNumber',
    
    colProps: { span: 12 },
  },
  {
    label: '高',
    field: 'height',
    component: 'InputNumber',
    
    colProps: { span: 12 },
  },
  {
    label: '体积',
    field: 'volume',
    component: 'InputNumber',
    
    colProps: { span: 12 },
  },
  {
    label: '重量',
    field: 'weight',
    component: 'InputNumber',
    
    colProps: { span: 12 },
  },
  {
    label: '状态',
    field: 'status',
    component: 'JDictSelectTag',
    componentProps: { dictCode: 'wms_status' },
    
    colProps: { span: 12 },
  },
];
