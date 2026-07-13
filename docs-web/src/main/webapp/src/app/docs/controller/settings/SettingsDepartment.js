'use strict';

angular.module('docs').controller('SettingsDepartment', function($scope, Restangular) {
  $scope.departments = [];
  $scope.showAddModal = false;
  $scope.showUserModal = false;
  $scope.editingDept = null;
  $scope.currentDept = null;
  $scope.deptUsers = [];
  $scope.availableUsers = [];
  $scope.searchUser = '';
  $scope.formData = {};

  $scope.loadDepartments = function() {
    Restangular.all('department').getList().then(function(data) {
      $scope.departments = data;
    });
  };

  $scope.getIndent = function(level) {
    return new Array(level || 0);
  };

  $scope.openAddModal = function() {
    $scope.editingDept = null;
    $scope.formData = { name: '', parentId: '', code: '', sortOrder: 0 };
    Restangular.all('department').getList().then(function(data) {
      $scope.parentDepartments = data;
    });
    $scope.showAddModal = true;
  };

  $scope.editDepartment = function(dept) {
    $scope.editingDept = dept;
    $scope.formData = {
      name: dept.name,
      parentId: dept.parentId || '',
      code: dept.code || '',
      sortOrder: dept.sortOrder || 0
    };
    Restangular.all('department').getList().then(function(data) {
      $scope.parentDepartments = data.filter(function(d) { return d.id !== dept.id; });
    });
    $scope.showAddModal = true;
  };

  $scope.closeModal = function() {
    $scope.showAddModal = false;
    $scope.editingDept = null;
    $scope.formData = {};
  };

  $scope.saveDepartment = function() {
    if ($scope.editingDept) {
      Restangular.one('department', $scope.editingDept.id).post('', $scope.formData).then(function() {
        $scope.closeModal();
        $scope.loadDepartments();
      });
    } else {
      Restangular.one('department').put($scope.formData).then(function() {
        $scope.closeModal();
        $scope.loadDepartments();
      });
    }
  };

  $scope.deleteDepartment = function(dept) {
    if (confirm('确定要删除部门 ' + dept.name + ' 吗？')) {
      Restangular.one('department', dept.id).remove().then(function() {
        $scope.loadDepartments();
      });
    }
  };

  $scope.viewUsers = function(dept) {
    $scope.currentDept = dept;
    Restangular.one('user/department/users').get({ department: dept.id }).then(function(data) {
      $scope.deptUsers = data.users || [];
    });
    Restangular.all('user').getList().then(function(data) {
      $scope.availableUsers = data.filter(function(u) {
        return !$scope.deptUsers.some(function(du) { return du.username === u.username; });
      });
    });
    $scope.showUserModal = true;
  };

  $scope.closeUserModal = function() {
    $scope.showUserModal = false;
    $scope.currentDept = null;
    $scope.deptUsers = [];
    $scope.availableUsers = [];
    $scope.searchUser = '';
  };

  $scope.addUser = function(user) {
    Restangular.one('user', user.username).post('department', { department_id: $scope.currentDept.id }).then(function() {
      $scope.deptUsers.push(user);
      $scope.availableUsers = $scope.availableUsers.filter(function(u) { return u.username !== user.username; });
    });
  };

  $scope.removeUser = function(user) {
    Restangular.one('user', user.username).post('department', { department_id: '' }).then(function() {
      $scope.deptUsers = $scope.deptUsers.filter(function(u) { return u.username !== user.username; });
      $scope.availableUsers.push(user);
    });
  };

  $scope.loadDepartments();
});