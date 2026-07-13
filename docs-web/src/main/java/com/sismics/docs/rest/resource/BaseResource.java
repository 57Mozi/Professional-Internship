package com.sismics.docs.rest.resource;

import com.google.common.collect.Lists;
import com.sismics.docs.core.constant.SecrecyLevel;
import com.sismics.docs.core.constant.UserSecrecyLevel;
import com.sismics.docs.core.dao.UserDao;
import com.sismics.docs.core.dao.dto.DocumentDto;
import com.sismics.docs.core.model.jpa.User;
import com.sismics.docs.rest.constant.BaseFunction;
import com.sismics.rest.exception.ForbiddenClientException;
import com.sismics.security.IPrincipal;
import com.sismics.security.UserPrincipal;
import com.sismics.util.context.ThreadLocalContext;
import com.sismics.util.filter.SecurityFilter;

import jakarta.persistence.EntityManager;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;

import java.security.Principal;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Base class of REST resources.
 * 
 * @author jtremeaux
 */
@Consumes(MediaType.APPLICATION_FORM_URLENCODED)
@Produces(MediaType.APPLICATION_JSON)
public abstract class BaseResource {
    /**
     * @apiDefine admin Admin
     * Only the admin user can access this resource
     */

    /**
     * @apiDefine user Authenticated user
     * All authenticated users can access this resource
     */

    /**
     * @apiDefine none Anonymous user
     * This resource can be accessed anonymously
     */

    /**
     * @apiDefine server Server error
     */

    /**
     * @apiDefine client Client error
     */

    /**
     * Injects the HTTP request.
     */
    @Context
    protected HttpServletRequest request;
    
    /**
     * Application key.
     */
    @QueryParam("app_key")
    protected String appKey;
    
    /**
     * Principal of the authenticated user.
     */
    protected IPrincipal principal;

    /**
     * This method is used to check if the user is authenticated.
     * 
     * @return True if the user is authenticated and not anonymous
     */
    protected boolean authenticate() {
        Principal principal = (Principal) request.getAttribute(SecurityFilter.PRINCIPAL_ATTRIBUTE);
        if (principal instanceof IPrincipal) {
            this.principal = (IPrincipal) principal;
            return !this.principal.isAnonymous();
        } else {
            return false;
        }
    }
    
    /**
     * Checks if the user has a base function. Throw an exception if the check fails.
     * 
     * @param baseFunction Base function to check
     */
    void checkBaseFunction(BaseFunction baseFunction) {
        if (!hasBaseFunction(baseFunction)) {
            throw new ForbiddenClientException();
        }
    }
    
    /**
     * Checks if the user has a base function.
     * 
     * @param baseFunction Base function to check
     * @return True if the user has the base function
     */
    boolean hasBaseFunction(BaseFunction baseFunction) {
        if (!(principal instanceof UserPrincipal)) {
            return false;
        }
        Set<String> baseFunctionSet = ((UserPrincipal) principal).getBaseFunctionSet();
        return baseFunctionSet != null && baseFunctionSet.contains(baseFunction.name());
    }
    
    /**
     * Returns a list of ACL target ID.
     * 
     * @param shareId Share ID (optional)
     * @return List of ACL target ID
     */
    List<String> getTargetIdList(String shareId) {
        List<String> targetIdList = Lists.newArrayList(principal.getGroupIdSet());
        if (principal.getId() != null) {
            targetIdList.add(principal.getId());
        }
        if (shareId != null) {
            targetIdList.add(shareId);
        }
        return targetIdList;
    }

    /**
     * 记录文档使用情况。
     *
     * @param documentId 文档 ID
     * @param type 使用类型
     */
    protected void recordDocumentAccess(String documentId, String type) {
        if (documentId == null || principal == null || principal.isAnonymous()) {
            return;
        }
        EntityManager em = ThreadLocalContext.get().getEntityManager();
        em.createNativeQuery("insert into T_DOCUMENT_ACCESS (DAC_ID_C, DAC_IDDOCUMENT_C, DAC_IDUSER_C, DAC_TYPE_C, DAC_IP_C, DAC_CREATEDATE_D) values (:id, :documentId, :userId, :type, :ip, :createDate)")
                .setParameter("id", UUID.randomUUID().toString())
                .setParameter("documentId", documentId)
                .setParameter("userId", principal.getId())
                .setParameter("type", type)
                .setParameter("ip", request != null ? request.getRemoteAddr() : null)
                .setParameter("createDate", new Date())
                .executeUpdate();
    }

    /**
     * 检查公文阅读/下载权限：普通策略 + 特殊限定范围。
     *
     * @param documentDto 公文
     */
    protected void checkGovernmentDocumentReadAccess(DocumentDto documentDto) {
        if (documentDto == null || documentDto.getSecrecyLevel() == null) {
            return;
        }

        SecrecyLevel documentLevel;
        try {
            documentLevel = SecrecyLevel.valueOf(documentDto.getSecrecyLevel().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ForbiddenClientException();
        }

        if (principal.isAnonymous()) {
            if (documentLevel != SecrecyLevel.PUBLIC) {
                throw new ForbiddenClientException();
            }
            return;
        }

        if (isBusinessAccessBypassUser()) {
            return;
        }

        User currentUser = new UserDao().getById(principal.getId());
        UserSecrecyLevel userLevel = currentUser == null ?
                UserSecrecyLevel.UNCLASSIFIED :
                UserSecrecyLevel.fromString(currentUser.getSecrecyLevel());
        if (!userLevel.canAccess(documentLevel)) {
            throw new ForbiddenClientException();
        }

        if (!matchesUserAccessPolicy(documentDto, userLevel)) {
            throw new ForbiddenClientException();
        }

        if (!matchesDocumentSpecialScope(documentDto.getId())) {
            throw new ForbiddenClientException();
        }
    }

    /**
     * 检查公文下载权限：先满足查看权限，再满足下载策略。
     *
     * @param documentDto 公文
     */
    protected void checkGovernmentDocumentDownloadAccess(DocumentDto documentDto) {
        checkGovernmentDocumentReadAccess(documentDto);
        if (documentDto == null || isBusinessAccessBypassUser() || principal == null || principal.isAnonymous()) {
            return;
        }

        EntityManager em = ThreadLocalContext.get().getEntityManager();
        Number activePolicyCount = (Number) em.createNativeQuery("select count(*) from T_USER_ACCESS_POLICY p where p.UAP_IDUSER_C = :userId and p.UAP_DISABLED_B = false and p.UAP_DELETEDATE_D is null and (p.UAP_STARTDATE_D is null or p.UAP_STARTDATE_D <= CURRENT_TIMESTAMP) and (p.UAP_ENDDATE_D is null or p.UAP_ENDDATE_D >= CURRENT_TIMESTAMP)")
                .setParameter("userId", principal.getId())
                .getSingleResult();
        if (activePolicyCount.longValue() == 0) {
            return;
        }

        String levelSql = "(case :docLevel when 'PUBLIC' then 1 when 'INTERNAL' then 2 when 'SECRET' then 3 when 'CONFIDENTIAL' then 4 when 'TOP_SECRET' then 5 else 2 end)";
        String policyLevelSql = "(case p.UAP_MAXSECRECYLEVEL_C when 'PUBLIC' then 1 when 'INTERNAL' then 2 when 'SECRET' then 3 when 'CONFIDENTIAL' then 4 when 'TOP_SECRET' then 5 else 2 end)";
        Number matchCount = (Number) em.createNativeQuery("select count(*) from T_USER_ACCESS_POLICY p where p.UAP_IDUSER_C = :userId and p.UAP_DISABLED_B = false and p.UAP_DELETEDATE_D is null and p.UAP_ALLOWDOWNLOAD_B = true and (p.UAP_STARTDATE_D is null or p.UAP_STARTDATE_D <= CURRENT_TIMESTAMP) and (p.UAP_ENDDATE_D is null or p.UAP_ENDDATE_D >= CURRENT_TIMESTAMP) and ((p.UAP_ALLOWEDSECRECYLEVEL_C is not null and p.UAP_ALLOWEDSECRECYLEVEL_C <> '' and position(',' || :docLevel || ',' in ',' || p.UAP_ALLOWEDSECRECYLEVEL_C || ',') > 0) or ((p.UAP_ALLOWEDSECRECYLEVEL_C is null or p.UAP_ALLOWEDSECRECYLEVEL_C = '') and " + levelSql + " <= " + policyLevelSql + ")) and (p.UAP_ALLOWEDSTATUS_C is null or p.UAP_ALLOWEDSTATUS_C = '' or position(',' || :docStatus || ',' in ',' || p.UAP_ALLOWEDSTATUS_C || ',') > 0)")
                .setParameter("userId", principal.getId())
                .setParameter("docLevel", documentDto.getSecrecyLevel())
                .setParameter("docStatus", documentDto.getStatus())
                .getSingleResult();
        if (matchCount.longValue() == 0) {
            throw new ForbiddenClientException();
        }
    }

    /**
     * 系统类管理员可维护系统，不受普通用户业务策略约束。
     */
    protected boolean isBusinessAccessBypassUser() {
        if (principal == null || principal.isAnonymous()) {
            return false;
        }
        EntityManager em = ThreadLocalContext.get().getEntityManager();
        Object adminType;
        try {
            adminType = em.createNativeQuery("select USE_ADMINTYPE_C from T_USER where USE_ID_C = :userId and USE_DELETEDATE_D is null")
                    .setParameter("userId", principal.getId())
                    .getSingleResult();
        } catch (Exception e) {
            return false;
        }
        return "SYSTEM_ADMIN".equals(adminType) || "ARCHIVE_ADMIN".equals(adminType) || "SECURITY_ADMIN".equals(adminType);
    }

    /**
     * 普通用户访问策略：有策略时按策略限定，无策略时按用户自身密级兜底。
     */
    private boolean matchesUserAccessPolicy(DocumentDto documentDto, UserSecrecyLevel userLevel) {
        EntityManager em = ThreadLocalContext.get().getEntityManager();
        Number activePolicyCount = (Number) em.createNativeQuery("select count(*) from T_USER_ACCESS_POLICY p where p.UAP_IDUSER_C = :userId and p.UAP_DISABLED_B = false and p.UAP_DELETEDATE_D is null and (p.UAP_STARTDATE_D is null or p.UAP_STARTDATE_D <= CURRENT_TIMESTAMP) and (p.UAP_ENDDATE_D is null or p.UAP_ENDDATE_D >= CURRENT_TIMESTAMP)")
                .setParameter("userId", principal.getId())
                .getSingleResult();
        if (activePolicyCount.longValue() == 0) {
            return true;
        }

        String levelSql = "(case :docLevel when 'PUBLIC' then 1 when 'INTERNAL' then 2 when 'SECRET' then 3 when 'CONFIDENTIAL' then 4 when 'TOP_SECRET' then 5 else 2 end)";
        String policyLevelSql = "(case p.UAP_MAXSECRECYLEVEL_C when 'PUBLIC' then 1 when 'INTERNAL' then 2 when 'SECRET' then 3 when 'CONFIDENTIAL' then 4 when 'TOP_SECRET' then 5 else 2 end)";
        Number matchCount = (Number) em.createNativeQuery("select count(*) from T_USER_ACCESS_POLICY p where p.UAP_IDUSER_C = :userId and p.UAP_DISABLED_B = false and p.UAP_DELETEDATE_D is null and (p.UAP_STARTDATE_D is null or p.UAP_STARTDATE_D <= CURRENT_TIMESTAMP) and (p.UAP_ENDDATE_D is null or p.UAP_ENDDATE_D >= CURRENT_TIMESTAMP) and ((p.UAP_ALLOWEDSECRECYLEVEL_C is not null and p.UAP_ALLOWEDSECRECYLEVEL_C <> '' and position(',' || :docLevel || ',' in ',' || p.UAP_ALLOWEDSECRECYLEVEL_C || ',') > 0) or ((p.UAP_ALLOWEDSECRECYLEVEL_C is null or p.UAP_ALLOWEDSECRECYLEVEL_C = '') and " + levelSql + " <= " + policyLevelSql + ")) and (p.UAP_ALLOWEDSTATUS_C is null or p.UAP_ALLOWEDSTATUS_C = '' or position(',' || :docStatus || ',' in ',' || p.UAP_ALLOWEDSTATUS_C || ',') > 0)")
                .setParameter("userId", principal.getId())
                .setParameter("docLevel", documentDto.getSecrecyLevel())
                .setParameter("docStatus", documentDto.getStatus())
                .getSingleResult();
        return matchCount.longValue() > 0;
    }

    /**
     * 特殊文档限定范围优先：只要公文配置了限定范围，用户必须在范围内。
     */
    private boolean matchesDocumentSpecialScope(String documentId) {
        EntityManager em = ThreadLocalContext.get().getEntityManager();
        Number scopeCount = (Number) em.createNativeQuery("select count(*) from T_DOCUMENT_SCOPE sc where sc.DSC_IDDOCUMENT_C = :documentId and sc.DSC_DELETEDATE_D is null")
                .setParameter("documentId", documentId)
                .getSingleResult();
        if (scopeCount.longValue() == 0) {
            return true;
        }

        Number matchCount = (Number) em.createNativeQuery("select count(*) from T_DOCUMENT_SCOPE sc where sc.DSC_IDDOCUMENT_C = :documentId and sc.DSC_DELETEDATE_D is null and sc.DSC_TARGETID_C in (:targetIdList)")
                .setParameter("documentId", documentId)
                .setParameter("targetIdList", getTargetIdList(null))
                .getSingleResult();
        return matchCount.longValue() > 0;
    }
}
