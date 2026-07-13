'use strict';

/**
 * Incoming document registration controller.
 */
angular.module('docs').controller('DocumentIncoming', function($scope, $state, $http, $rootScope) {
  $scope.doc = {
    secrecyLevel: 'INTERNAL',
    urgency: 'NORMAL',
    copyCount: 1,
    receiveDate: new Date().toISOString().split('T')[0]
  };
  $scope.files = [];

  $scope.saveDraft = function() {
    $scope.doc.status = 'DRAFT';
    $scope.doc.classification = 'RECEIVE';
    $scope.doc.language = 'chi_sim';
    submitDocument($scope.doc);
  };

  $scope.submit = function() {
    $scope.doc.status = 'REVIEWING';
    $scope.doc.classification = 'RECEIVE';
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
    if (documentData.receiveDate) {
      documentData.receive_date = documentData.receiveDate;
      delete documentData.receiveDate;
    }
    if (documentData.fromUnit) {
      documentData.from_unit = documentData.fromUnit;
      delete documentData.fromUnit;
    }
    if (documentData.fromDocNo) {
      documentData.from_doc_no = documentData.fromDocNo;
      delete documentData.fromDocNo;
    }
    if (documentData.copyCount) {
      documentData.copy_count = documentData.copyCount;
      delete documentData.copyCount;
    }
    if (documentData.pageCount) {
      documentData.page_count = documentData.pageCount;
      delete documentData.pageCount;
    }

    $http.put('../api/document', $.param(documentData), {
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' }
    }).then(function(data) {
      alert('提交成功！');
      $state.go('document.govlist', { type: 'RECEIVE' });
    }, function(err) {
      alert('提交失败: ' + (err.data ? err.data.message : err.statusText));
    });
  }
});
