import { BasicColumn, FormSchema } from '/@/components/Table';

/** 列表列 */
export const columns: BasicColumn[] = [
  { title: '商品id', align: 'center', dataIndex: 'productId' },
  { title: '原始图片地址', align: 'center', dataIndex: 'original' },
  { title: '是否默认图片', align: 'center', dataIndex: 'isDefault_dictText', width: 100 },
  { title: '小图路径', align: 'center', dataIndex: 'small' },
  { title: '缩略图路径', align: 'center', dataIndex: 'thumbnail' },
  { title: '创建时间', align: 'center', dataIndex: 'createTime', width: 160 },
];

/** 查询条件 */
export const searchFormSchema: FormSchema[] = [
  { label: '商品id', field: 'productId', component: 'Input', colProps: { span: 6 } },
  { label: '原始图片地址', field: 'original', component: 'Input', colProps: { span: 6 } },
];

/** 新增/编辑表单 */
export const formSchema: FormSchema[] = [
  {
    label: '商品id',
    field: 'productId',
    component: 'Input',
    
    colProps: { span: 12 },
  },
  {
    label: '原始图片地址',
    field: 'original',
    component: 'Input',
    
    colProps: { span: 12 },
  },
  {
    label: '是否默认图片',
    field: 'isDefault',
    component: 'JDictSelectTag',
    componentProps: { dictCode: 'yn' },
    
    colProps: { span: 12 },
  },
  {
    label: '小图路径',
    field: 'small',
    component: 'Input',
    
    colProps: { span: 12 },
  },
  {
    label: '缩略图路径',
    field: 'thumbnail',
    component: 'Input',
    
    colProps: { span: 12 },
  },
];
