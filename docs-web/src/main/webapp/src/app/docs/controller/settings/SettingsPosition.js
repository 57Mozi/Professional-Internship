'use strict';

angular.module('docs').controller('SettingsPosition', function($scope, Restangular) {
  $scope.positions = [];
  $scope.departments = [];
  $scope.showAddModal = false;
  $scope.editingPos = null;
  $scope.filterDepartment = '';
  $scope.formData = {};

  $scope.loadDepartments = function() {
    Restangular.all('department').getList().then(function(data) {
      $scope.departments = data;
    });
  };

  $scope.loadPositions = function() {
    var params = {};
    if ($scope.filterDepartment) {
      params.department = $scope.filterDepartment;
    }
    Restangular.all('position').getList(params).then(function(data) {
      $scope.positions = data;
    });
  };

  $scope.getLevelName = function(level) {
    var map = {
      'LEVEL_1': '一级',
      'LEVEL_2': '二级',
      'LEVEL_3': '三级',
      'LEVEL_4': '四级',
      'LEVEL_5': '五级'
    };
    return map[level] || level || '-';
  };

  $scope.getLevelClass = function(level) {
    var map = {
      'LEVEL_1': 'label-danger',
      'LEVEL_2': 'label-warning',
      'LEVEL_3': 'label-info',
      'LEVEL_4': 'label-success',
      'LEVEL_5': 'label-default'
    };
    return map[level] || 'label-default';
  };

  $scope.openAddModal = function() {
    $scope.editingPos = null;
    $scope.formData = { name: '', departmentId: '', level: '', sortOrder: 0 };
    $scope.showAddModal = true;
  };

  $scope.editPosition = function(pos) {
    $scope.editingPos = pos;
    $scope.formData = {
      name: pos.name,
      departmentId: pos.departmentId || '',
      level: pos.level || '',
      sortOrder: pos.sortOrder || 0
    };
    $scope.showAddModal = true;
  };

  $scope.closeModal = function() {
    $scope.showAddModal = false;
    $scope.editingPos = null;
    $scope.formData = {};
  };

  $scope.savePosition = function() {
    if ($scope.editingPos) {
      Restangular.one('position', $scope.editingPos.id).post('', $scope.formData).then(function() {
        $scope.closeModal();
        $scope.loadPositions();
      });
    } else {
      Restangular.one('position').put($scope.formData).then(function() {
        $scope.closeModal();
        $scope.loadPositions();
      });
    }
  };

  $scope.deletePosition = function(pos) {
    if (confirm('确定要删除岗位 ' + pos.name + ' 吗？')) {
      Restangular.one('position', pos.id).remove().then(function() {
        $scope.loadPositions();
      });
    }
  };

  $scope.loadDepartments();
  $scope.loadPositions();
});