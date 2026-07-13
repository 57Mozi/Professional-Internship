'use strict';

/**
 * Outgoing document drafting controller.
 */
angular.module('docs').controller('DocumentOutgoing', function($scope, $state, $http, $rootScope) {
  $scope.today = new Date().toISOString().split('T')[0];
  $scope.doc = {
    secrecyLevel: 'INTERNAL',
    urgency: 'NORMAL',
    outgoingType: 'SEND'
  };
  $scope.files = [];

  $scope.saveDraft = function() {
    $scope.doc.status = 'DRAFT';
    $scope.doc.classification = 'SEND';
    $scope.doc.language = 'chi_sim';
    submitDocument($scope.doc);
  };

  $scope.submitForReview = function() {
    $scope.doc.status = 'REVIEWING';
    $scope.doc.classification = 'SEND';
    $scope.doc.language = 'chi_sim';
    submitDocument($scope.doc);
  };

  function submitDocument(doc) {
    var documentData = angular.copy(doc);
    
    if (documentData.classification) {
      documentData.classification_id = documentData.classification;
      delete documentData.classification;
    }
    if (documentData.secrecyLevel) {
      documentData.secrecy_level = documentData.secrecyLevel;
      delete documentData.secrecyLevel;
    }
    delete documentData.createDate;
    delete documentData.create_date;
    if (documentData.outgoingType) {
      documentData.outgoing_type = documentData.outgoingType;
      delete documentData.outgoingType;
    }
    if (documentData.mainRecipient) {
      documentData.main_recipient = documentData.mainRecipient;
      delete documentData.mainRecipient;
    }
    if (documentData.ccRecipient) {
      documentData.cc_recipient = documentData.ccRecipient;
      delete documentData.ccRecipient;
    }
    if (documentData.departmentId) {
      documentData.department_id = documentData.departmentId;
      delete documentData.departmentId;
    }

    $http.put('../api/document', $.param(documentData), {
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' }
    }).then(function(data) {
      alert('提交成功！');
      $state.go('document.govlist', { type: 'SEND' });
    }, function(err) {
      alert('提交失败: ' + (err.data ? err.data.message : err.statusText));
    });
  }

  $scope.execCmd = function(cmd) {
    document.execCommand(cmd, false, null);
    var editor = document.getElementById('docContentEditor');
    if (editor) editor.focus();
  };
});
