<template>
  <div>
    <BasicTable @register="registerTable" :rowSelection="rowSelection">
      <template #tableTitle>
        <a-button type="primary" preIcon="ant-design:plus-outlined" @click="handleAdd">新增</a-button>
        <a-button type="primary" preIcon="ant-design:export-outlined" @click="onExportXls">导出</a-button>
      </template>
      <template #action="{ record }">
        <TableAction :actions="getTableAction(record)" />
      </template>
    </BasicTable>

    <BasicModal @register="registerModal" :title="modalTitle" @ok="handleSubmit" :width="720" :destroyOnClose="true">
      <BasicForm @register="registerForm" />
    </BasicModal>
  </div>
</template>

<script lang="ts" name="warehouse-wmsStorageLocations" setup>
  import { ref, computed, unref } from 'vue';
  import { BasicTable, TableAction } from '/@/components/Table';
  import { BasicModal, useModal } from '/@/components/Modal';
  import { BasicForm, useForm } from '/@/components/Form';
  import { useListPage } from '/@/hooks/system/useListPage';
  import { columns, searchFormSchema, formSchema } from './WmsStorageLocations.data';
  import { list, deleteOne, saveOrUpdate, getExportUrl } from './WmsStorageLocations.api';

  const { tableContext, onExportXls } = useListPage({
    tableProps: {
      title: '储位',
      api: list,
      columns,
      canResize: false,
      formConfig: {
        schemas: searchFormSchema,
        autoSubmitOnEnter: true,
      },
      actionColumn: { width: 120, fixed: 'right' },
    },
    exportConfig: { name: '储位', url: getExportUrl },
  });

  const [registerTable, { reload }, { rowSelection }] = tableContext;

  const isUpdate = ref(true);
  const modalTitle = computed(() => (unref(isUpdate) ? '编辑储位' : '新增储位'));

  const [registerForm, { resetFields, setFieldsValue, validate }] = useForm({
    labelWidth: 100,
    schemas: formSchema,
    showActionButtonGroup: false,
    baseColProps: { span: 12 },
  });

  const [registerModal, { openModal }] = useModal();

  function handleAdd() {
    isUpdate.value = false;
    openModal(true, { isUpdate: false });
    resetFields();
  }

  function handleEdit(record: Recordable) {
    isUpdate.value = true;
    openModal(true, { record, isUpdate: true });
    setFieldsValue(record);
  }

  async function handleSubmit() {
    const values = await validate();
    await saveOrUpdate(values, unref(isUpdate));
    reload();
  }

  async function handleDelete(record: Recordable) {
    await deleteOne({ id: record.id }, handleSuccess);
  }

  function handleSuccess() {
    reload();
  }

  function getTableAction(record: Recordable) {
    return [
      { label: '编辑', onClick: handleEdit.bind(null, record) },
      {
        label: '删除',
        color: 'error',
        popConfirm: {
          title: '是否确认删除',
          confirm: handleDelete.bind(null, record),
          placement: 'topLeft',
        },
      },
    ];
  }
</script>

<style lang="less" scoped>
  :deep(.ant-picker),
  :deep(.ant-input-number) {
    width: 100%;
  }
</style>
