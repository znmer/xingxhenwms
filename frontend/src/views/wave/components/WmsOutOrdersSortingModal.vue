<template>
  <BasicModal v-bind="$attrs" @register="registerModal" destroyOnClose :title="title" :width="896" @ok="handleSubmit">
    <BasicForm @register="registerForm" ref="formRef" name="WmsOutOrdersForm"/>
    <!-- 子表单区域 -->
    <a-tabs v-model:activeKey="activeKey" animated @change="handleChangeTabs">
      <a-tab-pane tab="出库单明细" key="wmsOutOrdersItems" :forceRender="true">
        <JVxeTable
          toolbar
          :toolbarConfig="toolbarConfig"
          rowSelection
          keep-source
          resizable
          ref="wmsOutOrdersItems"
          :loading="wmsOutOrdersItemsTable.loading"
          :columns="wmsOutOrdersItemsTable.columns"
          :dataSource="wmsOutOrdersItemsTable.dataSource"
          :height="340"
          :rowNumber="true"
          >
        <template #toolbarSuffix>
          <a-button type="primary" @click="completeSortingHandler" preIcon="ant-design:copy-outlined">完成分拣</a-button>
        </template>
        </JVxeTable>
      </a-tab-pane>
    </a-tabs>
  </BasicModal>
</template>

<script lang="ts" setup>
    import {ref, computed, unref,reactive} from 'vue';
    import {BasicModal, useModalInner} from '@/components/Modal';
    import {BasicForm, useForm} from '@/components/Form';
    import { JVxeTable } from '@/components/jeecg/JVxeTable'
    import { useJvxeMethod } from '@/hooks/system/useJvxeMethods.ts'
    import {
      formSchema,
      wmsOutOrdersAllocationColumns,
      createWmsOutOrderItemsJVxeColumns
    } from '../../outorder/WmsOutOrders.data';
    import {saveOrUpdate,wmsOutOrdersItemsList} from '../../outorder/WmsOutOrders.api';
    import {completeSorting} from '../WmsTasks.api';
    import { VALIDATE_FAILED } from '@/utils/common/vxeUtils'
    import {createShipment} from "@/views/wave/WmsWaveMaster.api";
    // Emits声明
    const emit = defineEmits(['register','success']);
    const isUpdate = ref(true);
    const formDisabled = ref(true);
    const refKeys = ref(['wmsOutOrdersItems', 'wmsOutOrdersAllocation', ]);
    const activeKey = ref('wmsOutOrdersItems');
    const wmsOutOrdersItems = ref();
    const wmsOutOrdersAllocation = ref();
    const tableRefs = {wmsOutOrdersItems, wmsOutOrdersAllocation, };

    const toolbarConfig = reactive({
      // add 新增按钮；remove 删除按钮；clearSelection 清空选择按钮
      btn: [],
      slot:['prefix','suffix']
    });

    const wmsOutOrdersAllocationTable = reactive({
          loading: false,
          dataSource: [],
          columns:wmsOutOrdersAllocationColumns
    })
    //表单配置
    const [registerForm, {setProps,resetFields, setFieldsValue,getFieldsValue, validate}] = useForm({
        schemas: [],
        showActionButtonGroup: false,
        baseColProps: {span: 12}
    });
    const wmsOutOrdersItemsTable = reactive({
      loading: false,
      dataSource: [],
      columns:createWmsOutOrderItemsJVxeColumns(getFieldsValue)
    })
     //表单赋值
    const [registerModal, {setModalProps, closeModal}] = useModalInner(async (data) => {
        //重置表单
        await reset();
        setModalProps({confirmLoading: false,showCancelBtn:data?.showFooter,showOkBtn:data?.showFooter});
        isUpdate.value = !!data?.isUpdate;
        formDisabled.value = !data?.showFooter;
        if (unref(isUpdate)) {
            //表单赋值
            await setFieldsValue({
                ...data.record,
            });
             requestSubTableData(wmsOutOrdersItemsList, {id:data?.record?.id}, wmsOutOrdersItemsTable)
        }
        // 隐藏底部时禁用整个表单
       setProps({ disabled: !data?.showFooter })
    });
    //方法配置
    const [handleChangeTabs,handleSubmit,requestSubTableData,formRef] = useJvxeMethod(requestAddOrEdit,classifyIntoFormData,tableRefs,activeKey,refKeys);
    //设置标题
    const title = computed(() => (!unref(isUpdate) ? '新增' : !unref(formDisabled) ? '编辑' : '详情'));

    async function reset(){
      await resetFields();
      activeKey.value = 'wmsOutOrdersItems';
      wmsOutOrdersItemsTable.dataSource = [];
      wmsOutOrdersAllocationTable.dataSource = [];
    }
    function classifyIntoFormData(allValues) {
         let main = Object.assign({}, allValues.formValue)
         return {
           ...main, // 展开
           wmsOutOrdersItemsList: allValues.tablesValue[0].tableData,
           wmsOutOrdersAllocationList: allValues.tablesValue[1].tableData,
         }
       }
    //表单提交事件
    async function requestAddOrEdit(values) {
        try {
            setModalProps({confirmLoading: true});
            //提交表单
            await saveOrUpdate(values, isUpdate.value);
            //关闭弹窗
            closeModal();
            //刷新列表
            emit('success');
        } finally {
            setModalProps({confirmLoading: false});
        }
    }
    function completeSortingHandler(){
      //获取选中的行
      let selectionData = wmsOutOrdersItems.value!.getSelectionData();
      // console.log(selectionData);
      //取中selectionData中的商品id
      let ids = selectionData.map(item => item.id);
       completeSorting(selectionData,handleSuccess)
       // completeSorting({outOrderItemIds:ids},handleSuccess)
    }
    function handleSuccess(){

    }
</script>

<style lang="less" scoped>
	/** 时间和数字输入框样式 */
  :deep(.ant-input-number) {
    width: 100%;
  }

  :deep(.ant-calendar-picker) {
    width: 100%;
  }
</style>
