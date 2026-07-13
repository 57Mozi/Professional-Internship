'use strict';

/**
 * 电子公文管理仪表盘控制器。
 */
angular.module('docs').controller('Dashboard', function($rootScope, $scope, Restangular) {
  $scope.stats = {
    visibleDocuments: 0,
    totalDocuments: 0,
    averageVersions: 0,
    activeUsers: 0,
    readCount: 0,
    downloadCount: 0,
    versionUpdateCount: 0
  };

  $scope.recentDocuments = [];
  $scope.secrecyStats = [];
  $scope.versionStats = [];
  $scope.usageStats = [];

  $scope.goTo = function(route) {
    if (route.indexOf('/') === 0) {
      window.location.hash = '#' + route;
    }
  };

  $scope.canImport = function() {
    return $rootScope.userInfo && (
      $rootScope.userInfo.admin_type === 'ARCHIVE_ADMIN' ||
      $rootScope.userInfo.admin_type === 'SYSTEM_ADMIN'
    );
  };

  $scope.getCurrentRoleName = function() {
    var type = $rootScope.userInfo && $rootScope.userInfo.admin_type;
    var map = {
      'ARCHIVE_ADMIN': '公文导入员 / 版本发布员',
      'NON_ADMIN': '公文查阅员',
      'SYSTEM_ADMIN': '系统运维管理员（扩展）',
      'SECURITY_ADMIN': '保密管理员（扩展）',
      'AUDIT_ADMIN': '安全审计员（扩展）'
    };
    return map[type] || '文档查阅员';
  };

  $scope.getSecrecyName = function(level) {
    var map = {
      'PUBLIC': '公开',
      'INTERNAL': '内部',
      'SECRET': '秘密',
      'CONFIDENTIAL': '机密',
      'TOP_SECRET': '绝密',
      'CORE_CLASSIFIED': '核心涉密',
      'MAJOR_CLASSIFIED': '重要涉密',
      'UNCLASSIFIED': '未定密'
    };
    return map[level] || level || '未分类';
  };

  $scope.percentWidth = function(percent) {
    return Math.max(0, Math.min(100, percent || 0)) + '%';
  };

  $scope.getClassificationClass = function(type) {
    var map = {
      'RECEIVE': 'label-primary',
      'SEND': 'label-success',
      'MINUTES': 'label-info',
      'NOTICE': 'label-warning',
      'REPORT': 'label-default',
      'REQUEST': 'label-danger',
      'INTERNAL': 'label-primary'
    };
    return map[type] || 'label-default';
  };

  $scope.getUrgencyClass = function(urgency) {
    var map = {
      'NORMAL': 'label-default',
      'URGENT': 'label-warning',
      'EMERGENCY': 'label-danger'
    };
    return map[urgency] || 'label-default';
  };

  Restangular.one('app').get().then(function(data) {
  });

  Restangular.one('document/list').get({ limit: 1 }).then(function(data) {
    $scope.stats.visibleDocuments = data.total || 0;
  });

  Restangular.one('document/list').get({ limit: 8, sort_column: 3, asc: false }).then(function(data) {
    if (data && data.documents) {
      $scope.recentDocuments = data.documents.slice(0, 8);
    }
  });

  Restangular.one('statistics').one('overview').get().then(function(data) {
    $scope.stats.totalDocuments = data.document_count || $scope.stats.visibleDocuments;
    $scope.stats.activeUsers = data.user_count || 0;
    $scope.stats.readCount = data.read_count || 0;
    $scope.stats.downloadCount = data.download_count || 0;
    $scope.stats.versionUpdateCount = data.version_update_count || 0;
  }, function() {
    $scope.stats.totalDocuments = $scope.stats.visibleDocuments;
  });

  Restangular.one('statistics').one('secrecy').get().then(function(data) {
    $scope.secrecyStats = data.data || data.statistics || [];
  }, function() {});

  Restangular.one('statistics').one('version').get().then(function(data) {
    $scope.stats.averageVersions = data.average_versions || 0;
    $scope.versionStats = data.top10_frequent || data.statistics || [];
  }, function() {});

  Restangular.one('statistics').one('usage').get().then(function(data) {
    $scope.usageStats = data.top_users || data.statistics || [];
  }, function() {});
});
