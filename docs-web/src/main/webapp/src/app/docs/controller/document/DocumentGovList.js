'use strict';

angular.module('docs').controller('DocumentGovList', function($scope, $state, $stateParams, Restangular) {
  $scope.documents = [];
  $scope.totalCount = 0;
  $scope.currentPage = 1;
  $scope.pageSize = 15;
  $scope.searchQuery = '';
  $scope.listType = $stateParams.type || '';
  $scope.filterSecrecy = null;
  $scope.filterStatus = $stateParams.status || null;
  $scope.categoryOverview = !$scope.listType && !$scope.filterStatus;

  $scope.categoryCards = [
    { code: 'RECEIVE', name: '收文', icon: 'fa-inbox', desc: '上级来文、外部来文、收文登记材料', count: 0 },
    { code: 'SEND', name: '发文', icon: 'fa-paper-plane', desc: '单位发文、正式发布公文、签发材料', count: 0 },
    { code: 'MINUTES', name: '会议纪要', icon: 'fa-clipboard-list', desc: '会议记录、议定事项、落实清单', count: 0 },
    { code: 'NOTICE', name: '通知公告', icon: 'fa-bullhorn', desc: '通知、公告、公示、工作提醒', count: 0 },
    { code: 'REPORT', name: '工作报告', icon: 'fa-chart-line', desc: '总结、计划、调研、专项报告', count: 0 },
    { code: 'REQUEST', name: '请示报告', icon: 'fa-file-signature', desc: '请示、批复、专项申报材料', count: 0 },
    { code: 'INTERNAL', name: '内部资料', icon: 'fa-folder-open', desc: '内部参考、台账、归档清册', count: 0 }
  ];

  var classificationNames = {
    'RECEIVE': '收文',
    'SEND': '发文',
    'MINUTES': '会议纪要',
    'NOTICE': '通知公告',
    'REPORT': '工作报告',
    'REQUEST': '请示报告',
    'INTERNAL': '内部文件'
  };

  $scope.getClassificationName = function(code) {
    return classificationNames[code] || code || '内部文件';
  };

  $scope.getClassificationClass = function(code) {
    var map = {
      'RECEIVE': 'label-primary',
      'SEND': 'label-success',
      'MINUTES': 'label-info',
      'NOTICE': 'label-warning',
      'REPORT': 'label-default',
      'REQUEST': 'label-danger',
      'INTERNAL': 'label-primary'
    };
    return map[code] || 'label-default';
  };

  $scope.getSecrecyName = function(level) {
    var map = {
      'PUBLIC': '公开',
      'INTERNAL': '内部',
      'SECRET': '秘密',
      'CONFIDENTIAL': '机密',
      'TOP_SECRET': '绝密'
    };
    return map[level] || map['INTERNAL'];
  };

  $scope.getStatusName = function(status) {
    var map = {
      'DRAFT': '拟稿',
      'REVIEWING': '审核中',
      'APPROVED': '已签发',
      'ISSUED': '已分发',
      'ARCHIVED': '已归档'
    };
    return map[status] || status || '拟稿';
  };

  $scope.getStatusClass = function(status) {
    var map = {
      'DRAFT': 'label-default',
      'REVIEWING': 'label-warning',
      'APPROVED': 'label-info',
      'ISSUED': 'label-success',
      'ARCHIVED': 'label-primary'
    };
    return map[status] || 'label-default';
  };

  $scope.getListTitle = function() {
    if ($scope.listType) {
      return $scope.getClassificationName($scope.listType);
    }
    if ($scope.filterStatus) {
      return $scope.getStatusName($scope.filterStatus);
    }
    return '公文库分类管理';
  };

  $scope.selectCategory = function(category) {
    $scope.listType = category.code;
    $scope.categoryOverview = false;
    $scope.currentPage = 1;
    $scope.loadDocuments();
  };

  $scope.switchCategory = function(code, $event) {
    if ($event) {
      $event.preventDefault();
      $event.stopPropagation();
    }
    $scope.listType = code;
    $scope.categoryOverview = false;
    $scope.currentPage = 1;
    $scope.loadDocuments();
  };

  $scope.backToCategories = function() {
    $scope.listType = '';
    $scope.filterStatus = null;
    $scope.searchQuery = '';
    $scope.categoryOverview = true;
    $scope.documents = [];
    $scope.totalCount = 0;
    $scope.loadCategoryStats();
  };

  $scope.loadCategoryStats = function() {
    Restangular.one('statistics').one('classification').get().then(function(data) {
      var stats = data.statistics || [];
      var countMap = {};
      stats.forEach(function(item) {
        countMap[item.type_code] = (countMap[item.type_code] || 0) + item.count;
      });
      $scope.categoryCards.forEach(function(card) {
        card.count = countMap[card.code] || 0;
      });
    }, function() {
      // 普通查阅员可能没有全局统计权限，保留分类入口但不显示数量。
    });
  };

  $scope.secrecyFilter = function(doc) {
    if (!$scope.filterSecrecy) return true;
    return doc.secrecyLevel === $scope.filterSecrecy;
  };

  $scope.statusFilter = function(doc) {
    if (!$scope.filterStatus) return true;
    return doc.status === $scope.filterStatus;
  };

  $scope.applySecrecyFilter = function(level, $event) {
    if ($event) {
      $event.preventDefault();
      $event.stopPropagation();
    }
    $scope.filterSecrecy = level || null;
    $scope.currentPage = 1;
    $scope.loadDocuments();
  };

  $scope.applyStatusFilter = function(status, $event) {
    if ($event) {
      $event.preventDefault();
      $event.stopPropagation();
    }
    $scope.filterStatus = status || null;
    $scope.currentPage = 1;
    $scope.loadDocuments();
  };

  $scope.loadDocuments = function() {
    var params = {
      limit: $scope.pageSize,
      offset: ($scope.currentPage - 1) * $scope.pageSize,
      sort_column: 3,
      asc: false
    };
    if ($scope.searchQuery) {
      params.search = $scope.searchQuery;
    }
    if ($scope.listType) {
      params['search[classification]'] = $scope.listType;
    }
    if ($scope.filterSecrecy) {
      params['search[secrecy_level]'] = $scope.filterSecrecy;
    }
    if ($scope.filterStatus) {
      params['search[status]'] = $scope.filterStatus;
    }

    Restangular.one('document/list').get(params).then(function(data) {
      if (data && data.documents) {
        $scope.documents = data.documents.map(function(d) {
          d.docNo = d.docNo || d.doc_no || d.identifier || '';
          d.classification = d.classification || d.classification_id || d.type || $scope.listType || 'INTERNAL';
          d.secrecyLevel = d.secrecyLevel || d.secrecy_level || 'INTERNAL';
          d.status = d.status || d.docStatus || d.doc_status || 'DRAFT';
          d.fromUnit = d.fromUnit || d.from_unit || d.source || '';
          d.docDate = d.docDate || d.doc_date;
          d.createDate = d.createDate || d.create_date;
          d.handlerDeptName = d.handlerDeptName || d.creator || '';
          return d;
        });
        $scope.totalCount = data.total || $scope.documents.length;
      } else {
        $scope.documents = [];
        $scope.totalCount = 0;
      }
    });
  };

  $scope.search = function($event) {
    if ($event && $event.keyCode !== 13) return;
    $scope.currentPage = 1;
    $scope.categoryOverview = false;
    $scope.loadDocuments();
  };

  $scope.pageChanged = function() {
    $scope.loadDocuments();
  };

  $scope.getTotalPages = function() {
    return Math.max(1, Math.ceil(($scope.totalCount || 0) / $scope.pageSize));
  };

  $scope.getPageNumbers = function() {
    var total = $scope.getTotalPages();
    var start = Math.max(1, $scope.currentPage - 2);
    var end = Math.min(total, start + 4);
    start = Math.max(1, end - 4);
    var pages = [];
    for (var i = start; i <= end; i++) {
      pages.push(i);
    }
    return pages;
  };

  $scope.goToPage = function(page, $event) {
    if ($event) {
      $event.preventDefault();
      $event.stopPropagation();
    }
    var total = $scope.getTotalPages();
    if (page < 1 || page > total || page === $scope.currentPage) {
      return;
    }
    $scope.currentPage = page;
    $scope.loadDocuments();
  };

  if ($scope.categoryOverview) {
    $scope.loadCategoryStats();
  } else {
    $scope.loadDocuments();
  }
});
