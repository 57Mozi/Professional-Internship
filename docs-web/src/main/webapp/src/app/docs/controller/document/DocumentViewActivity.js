'use strict';

/**
 * Document view activity controller.
 */
angular.module('docs').controller('DocumentViewActivity', function ($scope, $stateParams, Restangular) {
  $scope.usage = [];
  $scope.usageStats = {
    total: 0,
    readCount: 0,
    downloadCount: 0,
    uploadCount: 0,
    modifyCount: 0
  };

  Restangular.one('document', $stateParams.id).one('usage').get({
    limit: 100
  }).then(function(data) {
    $scope.usage = data.usage || [];
    $scope.usageStats = {
      total: data.total || 0,
      readCount: data.read_count || 0,
      downloadCount: data.download_count || 0,
      uploadCount: data.upload_count || 0,
      modifyCount: data.modify_count || 0
    };
  });

  Restangular.one('document', $stateParams.id).one('activity').get({
    limit: 50
  }).then(function(data) {
    $scope.logs = data.logs;
  });
});
