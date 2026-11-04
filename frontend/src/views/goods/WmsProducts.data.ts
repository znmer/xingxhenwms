import { BasicColumn, FormSchema } from '/@/components/Table';

/** 列表列 */
export const columns: BasicColumn[] = [
  { title: '商品名称', align: 'center', dataIndex: 'productName' },
  { title: '商品编码', align: 'center', dataIndex: 'productCode' },
  { title: '状态', align: 'center', dataIndex: 'status_dictText', width: 100 },
  { title: '货主id', align: 'center', dataIndex: 'ownerId' },
  { title: '商品条码', align: 'center', dataIndex: 'productBarcode' },
  { title: '宽', align: 'center', dataIndex: 'width' },
  { title: '长', align: 'center', dataIndex: 'length' },
  { title: '高', align: 'center', dataIndex: 'height' },
  { title: '创建时间', align: 'center', dataIndex: 'createTime', width: 160 },
];

/** 查询条件 */
export const searchFormSchema: FormSchema[] = [
  { label: '商品名称', field: 'productName', component: 'Input', colProps: { span: 6 } },
  { label: '货主id', field: 'ownerId', component: 'Input', colProps: { span: 6 } },
];

/** 新增/编辑表单 */
export const formSchema: FormSchema[] = [
  {
    label: '商品名称',
    field: 'productName',
    component: 'Input',
    required: true,
    colProps: { span: 12 },
  },
  {
    label: '货主id',
    field: 'ownerId',
    component: 'Input',
    required: true,
    colProps: { span: 12 },
  },
  {
    label: '商品编码',
    field: 'productCode',
    component: 'Input',
    
    colProps: { span: 12 },
  },
  {
    label: '商品条码',
    field: 'productBarcode',
    component: 'Input',
    
    colProps: { span: 12 },
  },
  {
    label: '宽',
    field: 'width',
    component: 'InputNumber',
    
    colProps: { span: 12 },
  },
  {
    label: '长',
    field: 'length',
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
    label: '毛重',
    field: 'grossWeight',
    component: 'InputNumber',
    
    colProps: { span: 12 },
  },
  {
    label: '净重',
    field: 'netWeight',
    component: 'InputNumber',
    
    colProps: { span: 12 },
  },
  {
    label: '商品一级分类id',
    field: 'categoryId',
    component: 'Input',
    
    colProps: { span: 12 },
  },
  {
    label: '包装规格',
    field: 'packagingSpec',
    component: 'Input',
    
    colProps: { span: 12 },
  },
];
