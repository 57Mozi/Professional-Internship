'use strict';

/**
 * User service.
 */
angular.module('docs').factory('User', function(Restangular, $http) {
  var userInfo = null;
  
  return {
    /**
     * Returns user info.
     * @param force If true, force reloading data
     */
    userInfo: function(force) {
      if (userInfo === null || force) {
        userInfo = Restangular.one('user').get();
      }
      return userInfo;
    },
    
    /**
     * Login an user.
     */
    login: function(user) {
      var loginData = {};
      if (user.username) loginData.username = user.username;
      if (user.password) loginData.password = user.password;
      if (user.code) loginData.code = user.code;
      if (user.remember !== undefined) loginData.remember = user.remember;
      
      return $http.post('../api/user/login', $.param(loginData), {
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' }
      });
    },
    
    /**
     * Logout the current user.
     */
    logout: function() {
      return Restangular.one('user').post('logout', {});
    }
  }
});