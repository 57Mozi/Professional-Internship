'use strict';

/**
 * Statistics controller.
 */
angular.module('docs').controller('Statistics', function ($scope, $q, Restangular) {
  $scope.loading = true;
  $scope.errors = [];
  $scope.overview = {};
  $scope.secrecy = [];
  $scope.classification = [];
  $scope.version = [];
  $scope.usage = [];
  $scope.topUsers = [];

  var secrecyLabels = {
    PUBLIC: '公开',
    INTERNAL: '内部',
    SECRET: '秘密',
    CONFIDENTIAL: '机密',
    TOP_SECRET: '绝密',
    UNCLASSIFIED: '未分类'
  };

  var usageLabels = {
    READ: '阅读',
    DOWNLOAD: '下载',
    VERSION_UPDATE: '版本更迭'
  };

  $scope.secrecyLabel = function (level) {
    return secrecyLabels[level] || level || '未分类';
  };

  $scope.percentWidth = function (percent) {
    return Math.max(0, Math.min(100, percent || 0)) + '%';
  };

  $scope.usageLabel = function (type) {
    return usageLabels[type] || type || '其他';
  };

  function load(name, request, assign) {
    return request.then(function (data) {
      assign(data);
    }, function () {
      $scope.errors.push(name + '加载失败');
    });
  }

  $q.all([
    load('概览统计', Restangular.one('statistics').one('overview').get(), function (data) {
      $scope.overview = data;
    }),
    load('密级统计', Restangular.one('statistics').one('secrecy').get(), function (data) {
      $scope.secrecy = data.statistics || data.data || [];
    }),
    load('类型统计', Restangular.one('statistics').one('classification').get(), function (data) {
      $scope.classification = data.statistics || [];
    }),
    load('版本统计', Restangular.one('statistics').one('version').get(), function (data) {
      $scope.versionInfo = data;
      $scope.version = data.statistics || data.top10_frequent || [];
    }),
    load('使用统计', Restangular.one('statistics').one('usage').get(), function (data) {
      $scope.usageInfo = data;
      $scope.usage = data.statistics || data.actions || [];
      $scope.topUsers = data.top_users || [];
    })
  ]).finally(function () {
    $scope.loading = false;
  });
});
