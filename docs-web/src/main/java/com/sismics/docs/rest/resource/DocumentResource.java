package com.sismics.docs.rest.resource;

import com.google.common.collect.Lists;
import com.sismics.docs.core.constant.AclType;
import com.sismics.docs.core.constant.ConfigType;
import com.sismics.docs.core.constant.Constants;
import com.sismics.docs.core.constant.PermType;
import com.sismics.docs.core.constant.SecrecyLevel;
import com.sismics.docs.core.constant.UserSecrecyLevel;
import com.sismics.docs.core.dao.AclDao;
import com.sismics.docs.core.dao.ContributorDao;
import com.sismics.docs.core.dao.DocumentDao;
import com.sismics.docs.core.dao.FileDao;
import com.sismics.docs.core.dao.RelationDao;
import com.sismics.docs.core.dao.RouteStepDao;
import com.sismics.docs.core.dao.TagDao;
import com.sismics.docs.core.dao.UserDao;
import com.sismics.docs.core.dao.criteria.DocumentCriteria;
import com.sismics.docs.core.dao.criteria.TagCriteria;
import com.sismics.docs.core.dao.dto.AclDto;
import com.sismics.docs.core.dao.dto.ContributorDto;
import com.sismics.docs.core.dao.dto.DocumentDto;
import com.sismics.docs.core.dao.dto.RelationDto;
import com.sismics.docs.core.dao.dto.RouteStepDto;
import com.sismics.docs.core.dao.dto.TagDto;
import com.sismics.docs.core.event.DocumentCreatedAsyncEvent;
import com.sismics.docs.core.event.DocumentDeletedAsyncEvent;
import com.sismics.docs.core.event.DocumentUpdatedAsyncEvent;
import com.sismics.docs.core.event.FileDeletedAsyncEvent;
import com.sismics.docs.core.model.context.AppContext;
import com.sismics.docs.core.model.jpa.Document;
import com.sismics.docs.core.model.jpa.File;
import com.sismics.docs.core.model.jpa.User;
import com.sismics.docs.core.util.ConfigUtil;
import com.sismics.docs.core.util.AuditLogUtil;
import com.sismics.docs.core.util.DocumentNoUtil;
import com.sismics.docs.core.util.DocumentUtil;
import com.sismics.docs.core.util.FileUtil;
import com.sismics.docs.core.util.MetadataUtil;
import com.sismics.docs.core.util.PdfUtil;
import com.sismics.docs.core.util.jpa.PaginatedList;
import com.sismics.docs.core.util.jpa.PaginatedLists;
import com.sismics.docs.core.util.jpa.SortCriteria;
import com.sismics.docs.rest.util.DocumentSearchCriteriaUtil;
import com.sismics.rest.exception.ClientException;
import com.sismics.rest.exception.ForbiddenClientException;
import com.sismics.rest.exception.ServerException;
import com.sismics.rest.util.AclUtil;
import com.sismics.rest.util.RestUtil;
import com.sismics.rest.util.ValidationUtil;
import com.sismics.util.EmailUtil;
import com.sismics.util.JsonUtil;
import com.sismics.util.context.ThreadLocalContext;
import com.sismics.util.mime.MimeType;
import jakarta.json.Json;
import jakarta.json.JsonArrayBuilder;
import jakarta.json.JsonObjectBuilder;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.FormParam;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HEAD;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.StreamingOutput;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.glassfish.jersey.media.multipart.FormDataBodyPart;
import org.glassfish.jersey.media.multipart.FormDataParam;

import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.Session;
import javax.mail.internet.MimeMessage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;

/**
 * Document REST resources.
 *
 * @author bgamard
 */
@Path("/document")
public class DocumentResource extends BaseResource {
    private static final List<String> URGENCY_VALUES = Arrays.asList("NORMAL", "URGENT", "EMERGENCY");
    private static final List<String> STATUS_VALUES = Arrays.asList("DRAFT", "REVIEWING", "APPROVED", "ISSUED", "ARCHIVED", "REJECTED", "DESTROYED");


    /**
     * Returns a document.
     *
     * @api {get} /document/:id Get a document
     * @apiName GetDocument
     * @apiGroup Document
     * @apiParam {String} id Document ID
     * @apiParam {String} [share] Share ID
     * @apiParam {Boolean} [files] If true includes files information
     * @apiSuccess {String} id ID
     * @apiSuccess {String} title Title
     * @apiSuccess {String} description Description
     * @apiSuccess {Number} create_date Create date (timestamp)
     * @apiSuccess {Number} update_date Update date (timestamp)
     * @apiSuccess {String} language Language
     * @apiSuccess {Boolean} shared True if the document is shared
     * @apiSuccess {Number} file_count Number of files in this document
     * @apiSuccess {Object[]} tags List of tags
     * @apiSuccess {String} tags.id ID
     * @apiSuccess {String} tags.name Name
     * @apiSuccess {String} tags.color Color
     * @apiSuccess {String} subject Subject
     * @apiSuccess {String} identifier Identifier
     * @apiSuccess {String} publisher Publisher
     * @apiSuccess {String} format Format
     * @apiSuccess {String} source Source
     * @apiSuccess {String} type Type
     * @apiSuccess {String} coverage Coverage
     * @apiSuccess {String} rights Rights
     * @apiSuccess {String} creator Username of the creator
     * @apiSuccess {String} file_id Main file ID
     * @apiSuccess {Boolean} writable True if the document is writable by the current user
     * @apiSuccess {Object[]} acls List of ACL
     * @apiSuccess {String} acls.id ID
     * @apiSuccess {String="READ","WRITE"} acls.perm Permission
     * @apiSuccess {String} acls.name Target name
     * @apiSuccess {String="USER","GROUP","SHARE"} acls.type Target type
     * @apiSuccess {Object[]} inherited_acls List of ACL not directly applied to this document
     * @apiSuccess {String="READ","WRITE"} inherited_acls.perm Permission
     * @apiSuccess {String} inherited_acls.source_id Source ID
     * @apiSuccess {String} inherited_acls.source_name Source name
     * @apiSuccess {String} inherited_acls.source_color The color of the Source
     * @apiSuccess {String} inherited_acls.id ID
     * @apiSuccess {String} inherited_acls.name Target name
     * @apiSuccess {String="USER","GROUP","SHARE"} inherited_acls.type Target type
     * @apiSuccess {Object[]} contributors List of users having contributed to this document
     * @apiSuccess {String} contributors.username Username
     * @apiSuccess {String} contributors.email E-mail
     * @apiSuccess {Object[]} relations List of document related to this one
     * @apiSuccess {String} relations.id ID
     * @apiSuccess {String} relations.title Title
     * @apiSuccess {String} relations.source True if this document is the source of the relation
     * @apiSuccess {Object} route_step The current active route step
     * @apiSuccess {String} route_step.name Route step name
     * @apiSuccess {String="APPROVE", "VALIDATE"} route_step.type Route step type
     * @apiSuccess {Boolean} route_step.transitionable True if the route step is actionable by the current user
     * @apiSuccess {Object[]} files List of files
     * @apiSuccess {String} files.id ID
     * @apiSuccess {String} files.name File name
     * @apiSuccess {String} files.version Zero-based version number
     * @apiSuccess {String} files.mimetype MIME type
     * @apiSuccess {String} files.create_date Create date (timestamp)
     * @apiSuccess {Object[]} metadata List of metadata
     * @apiSuccess {String} metadata.id ID
     * @apiSuccess {String} metadata.name Name
     * @apiSuccess {String="STRING","INTEGER","FLOAT","DATE","BOOLEAN"} metadata.type Type
     * @apiSuccess {Object} metadata.value Value
     * @apiError (client) NotFound Document not found
     * @apiPermission none
     * @apiVersion 1.5.0
     *
     * @param documentId Document ID
     * @param shareId Share ID
     * @return Response
     */
    @GET
    @Path("{id: [a-z0-9\\-]+}")
    public Response get(
            @PathParam("id") String documentId,
            @QueryParam("share") String shareId,
            @QueryParam("files") Boolean files) {
        authenticate();

        DocumentDao documentDao = new DocumentDao();
        DocumentDto documentDto = documentDao.getDocument(documentId, PermType.READ, getTargetIdList(shareId));
        if (documentDto == null) {
            throw new NotFoundException();
        }

        checkGovernmentDocumentReadAccess(documentDto);
        recordDocumentAccess(documentId, "READ");

        JsonObjectBuilder document = createDocumentObjectBuilder(documentDto)
                .add("creator", documentDto.getCreator())
                .add("coverage", JsonUtil.nullable(documentDto.getCoverage()))
                .add("file_count", documentDto.getFileCount())
                .add("format", JsonUtil.nullable(documentDto.getFormat()))
                .add("identifier", JsonUtil.nullable(documentDto.getIdentifier()))
                .add("publisher", JsonUtil.nullable(documentDto.getPublisher()))
                .add("rights", JsonUtil.nullable(documentDto.getRights()))
                .add("source", JsonUtil.nullable(documentDto.getSource()))
                .add("subject", JsonUtil.nullable(documentDto.getSubject()))
                .add("type", JsonUtil.nullable(documentDto.getType()))
                .add("classification_id", JsonUtil.nullable(documentDto.getClassificationId()))
                .add("secrecy_level", JsonUtil.nullable(documentDto.getSecrecyLevel()))
                .add("urgency", JsonUtil.nullable(documentDto.getUrgency()))
                .add("doc_no", JsonUtil.nullable(documentDto.getDocNo()))
                .add("from_unit", JsonUtil.nullable(documentDto.getFromUnit()))
                .add("handler_dept_id", JsonUtil.nullable(documentDto.getHandlerDeptId()))
                .add("handler_user_id", JsonUtil.nullable(documentDto.getHandlerUserId()))
                .add("retention", JsonUtil.nullable(documentDto.getRetention()))
                .add("archive_no", JsonUtil.nullable(documentDto.getArchiveNo()))
                .add("status", JsonUtil.nullable(documentDto.getStatus()))
                .add("restricted_usernames", JsonUtil.nullable(getRestrictedUsernames(documentId)))
                .add("checkout_user_id", JsonUtil.nullable(documentDto.getCheckoutUserId()))
                .add("checkout_user_name", JsonUtil.nullable(documentDto.getCheckoutUserName()));
        if (documentDto.getCheckoutTimestamp() != null) {
            document.add("checkout_date", documentDto.getCheckoutTimestamp());
        } else {
            document.addNull("checkout_date");
        }
        if (documentDto.getDocTimestamp() != null) {
            document.add("doc_date", documentDto.getDocTimestamp());
        } else {
            document.addNull("doc_date");
        }

        List<TagDto> tagDtoList = null;
        if (principal.isAnonymous()) {
            // No tags in anonymous mode (sharing)
            document.add("tags", Json.createArrayBuilder());
        } else {
            // Add tags visible by the current user on this document
            TagDao tagDao = new TagDao();
            tagDtoList = tagDao.findByCriteria(
                    new TagCriteria()
                            .setTargetIdList(getTargetIdList(null)) // No tags for shares
                            .setDocumentId(documentId),
                    new SortCriteria(1, true));
            document.add("tags", createTagsArrayBuilder(tagDtoList));
        }

        // Add ACL
        AclUtil.addAcls(document, documentId, getTargetIdList(shareId));

        // Add computed ACL
        if (tagDtoList != null) {
            JsonArrayBuilder aclList = Json.createArrayBuilder();
            for (TagDto tagDto : tagDtoList) {
                AclDao aclDao = new AclDao();
                List<AclDto> aclDtoList = aclDao.getBySourceId(tagDto.getId(), AclType.USER);
                for (AclDto aclDto : aclDtoList) {
                    aclList.add(Json.createObjectBuilder()
                            .add("perm", aclDto.getPerm().name())
                            .add("source_id", tagDto.getId())
                            .add("source_name", tagDto.getName())
                            .add("source_color", tagDto.getColor())
                            .add("id", aclDto.getTargetId())
                            .add("name", JsonUtil.nullable(aclDto.getTargetName()))
                            .add("type", aclDto.getTargetType()));
                }
            }
            document.add("inherited_acls", aclList);
        }

        // Add contributors
        ContributorDao contributorDao = new ContributorDao();
        List<ContributorDto> contributorDtoList = contributorDao.getByDocumentId(documentId);
        JsonArrayBuilder contributorList = Json.createArrayBuilder();
        for (ContributorDto contributorDto : contributorDtoList) {
            contributorList.add(Json.createObjectBuilder()
                    .add("username", contributorDto.getUsername())
                    .add("email", contributorDto.getEmail()));
        }
        document.add("contributors", contributorList);

        // Add relations
        RelationDao relationDao = new RelationDao();
        List<RelationDto> relationDtoList = relationDao.getByDocumentId(documentId);
        JsonArrayBuilder relationList = Json.createArrayBuilder();
        for (RelationDto relationDto : relationDtoList) {
            relationList.add(Json.createObjectBuilder()
                    .add("id", relationDto.getId())
                    .add("title", relationDto.getTitle())
                    .add("source", relationDto.isSource()));
        }
        document.add("relations", relationList);

        // Add current route step
        RouteStepDto routeStepDto = new RouteStepDao().getCurrentStep(documentId);
        if (routeStepDto != null && !principal.isAnonymous()) {
            JsonObjectBuilder step = routeStepDto.toJson();
            step.add("transitionable", getTargetIdList(null).contains(routeStepDto.getTargetId()));
            document.add("route_step", step);
        }

        // Add custom metadata
        MetadataUtil.addMetadata(document, documentId);

        // Add files
        if (Boolean.TRUE == files) {
            FileDao fileDao = new FileDao();
            List<File> fileList = fileDao.getByDocumentsIds(Collections.singleton(documentId));

            JsonArrayBuilder filesArrayBuilder = Json.createArrayBuilder();
            for (File fileDb : fileList) {
                filesArrayBuilder.add(RestUtil.fileToJsonObjectBuilder(fileDb));
            }

            document.add("files", filesArrayBuilder);
        }

        return Response.ok().entity(document.build()).build();
    }

    /**
     * Export a document to PDF.
     *
     * @api {get} /document/:id/pdf Export a document to PDF
     * @apiName GetDocumentPdf
     * @apiGroup Document
     * @apiParam {String} id Document ID
     * @apiParam {String} share Share ID
     * @apiParam {Boolean} metadata If true, export metadata
     * @apiParam {Boolean} fitimagetopage If true, fit the images to pages
     * @apiParam {Number} margin Margin around the pages, in millimeter
     * @apiParam {Boolean} watermark If true, add watermark with user info
     * @apiSuccess {String} pdf The whole response is the PDF file
     * @apiError (client) NotFound Document not found
     * @apiError (client) ValidationError Validation error
     * @apiPermission none
     * @apiVersion 1.5.0
     *
     * @param documentId Document ID
     * @param shareId Share ID
     * @param metadata Export metadata
     * @param fitImageToPage Fit images to page
     * @param marginStr Margins
     * @param watermark Add watermark
     * @return Response
     */
    @GET
    @Path("{id: [a-z0-9\\-]+}/pdf")
    public Response getPdf(
            @PathParam("id") String documentId,
            @QueryParam("share") String shareId,
            final @QueryParam("metadata") Boolean metadata,
            final @QueryParam("fitimagetopage") Boolean fitImageToPage,
            @QueryParam("margin") String marginStr,
            @QueryParam("watermark") @DefaultValue("true") Boolean watermark) {
        authenticate();

        // Validate input
        final int margin = ValidationUtil.validateInteger(marginStr, "margin");

        // Get document and check read permission
        DocumentDao documentDao = new DocumentDao();
        final DocumentDto documentDto = documentDao.getDocument(documentId, PermType.READ, getTargetIdList(shareId));
        if (documentDto == null) {
            throw new NotFoundException();
        }
        checkGovernmentDocumentDownloadAccess(documentDto);
        recordDocumentAccess(documentId, "DOWNLOAD");

        // Get files
        FileDao fileDao = new FileDao();
        UserDao userDao = new UserDao();
        final List<File> fileList = fileDao.getByDocumentId(null, documentId);
        for (File file : fileList) {
            // A file is always encrypted by the creator of it
            // Store its private key to decrypt it
            User user = userDao.getById(file.getUserId());
            file.setPrivateKey(user.getPrivateKey());
        }

        final String userId = principal.getId();
        final String userName = principal.getName();

        // Convert to PDF
        StreamingOutput stream = outputStream -> {
            try {
                PdfUtil.convertToPdf(documentDto, fileList, fitImageToPage, metadata, margin, watermark, userId, userName, outputStream);
            } catch (Exception e) {
                throw new IOException(e);
            }
        };

        return Response.ok(stream)
                .header("Content-Type", MimeType.APPLICATION_PDF)
                .header("Content-Disposition", "inline; filename=\"" + documentDto.getTitle() + ".pdf\"")
                .build();
    }

    /**
     * Returns all documents, if a parameter is considered invalid, the search result will be empty.
     *
     * @api {get} /document/list Get documents
     * @apiName GetDocumentList
     * @apiGroup Document
     *
     * @apiParam {String} [limit] Total number of documents to return (default is <code>10</code>)
     * @apiParam {String} [offset] Start at this index (default is <code>0</code>)
     * @apiParam {Number} [sort_column] Column index to sort on
     * @apiParam {Boolean} [asc] If <code>true</code> sorts in ascending order
     * @apiParam {String} [search] Search query (see "Document search syntax" on the top of the page for explanations) when the input is entered by a human.
     * @apiParam {Boolean} [files] If <code>true</code> includes files information
     *
     * @apiParam {String} [search[after]] The document must have been created after or at the value moment, accepted format is <code>yyyy-MM-dd</code>
     * @apiParam {String} [search[before]] The document must have been created before or at the value moment, accepted format is <code>yyyy-MM-dd</code>
     * @apiParam {String} [search[by]] The document must have been created by the specified creator's username with an exact match, the user must not be deleted
     * @apiParam {String} [search[full]] Used as a search criteria for all fields including the document's files content, several comma-separated values can be specified and the document must match any of them
     * @apiParam {String} [search[lang]] The document must be of the specified language (example: <code>en</code>)
     * @apiParam {String} [search[mime]] The document must be of the specified mime type (example: <code>image/png</code>)
     * @apiParam {String} [search[simple]] Used as a search criteria for all fields except the document's files content, several comma-separated values can be specified and the document must match any of them
     * @apiParam {Boolean} [search[shared]] If <code>true</code> the document must be shared, else it is ignored
     * @apiParam {String} [search[tag]] The document must contain a tag or a child of a tag that starts with the value, case is ignored, several comma-separated values can be specified and the document must match all tag filters
     * @apiParam {String} [search[nottag]] The document must not contain a tag or a child of a tag that starts with the value, case is ignored, several comma-separated values can be specified and the document must match all tag filters
     * @apiParam {String} [search[title]] The document's title must be the value, several comma-separated values can be specified and the document must match any of the titles
     * @apiParam {String} [search[uafter]] The document must have been updated after or at the value moment, accepted format is <code>yyyy-MM-dd</code>
     * @apiParam {String} [search[ubefore]] The document must have been updated before or at the value moment, accepted format is <code>yyyy-MM-dd</code>
     * @apiParam {String} [search[workflow]] If the value is <code>me</code> the document must have an active route, for other values the criteria is ignored
     *
     * @apiSuccess {Number} total Total number of documents
     * @apiSuccess {Object[]} documents List of documents
     * @apiSuccess {String} documents.id ID
     * @apiSuccess {String} documents.highlight Search highlight (for fulltext search)
     * @apiSuccess {String} documents.file_id Main file ID
     * @apiSuccess {String} documents.title Title
     * @apiSuccess {String} documents.description Description
     * @apiSuccess {Number} documents.create_date Create date (timestamp)
     * @apiSuccess {Number} documents.update_date Update date (timestamp)
     * @apiSuccess {String} documents.language Language
     * @apiSuccess {Boolean} documents.shared True if the document is shared
     * @apiSuccess {Boolean} documents.active_route True if a route is active on this document
     * @apiSuccess {Boolean} documents.current_step_name Name of the current route step
     * @apiSuccess {Number} documents.file_count Number of files in this document
     * @apiSuccess {Object[]} documents.tags List of tags
     * @apiSuccess {String} documents.tags.id ID
     * @apiSuccess {String} documents.tags.name Name
     * @apiSuccess {String} documents.tags.color Color
     * @apiSuccess {Object[]} documents.files List of files
     * @apiSuccess {String} documents.files.id ID
     * @apiSuccess {String} documents.files.name File name
     * @apiSuccess {String} documents.files.version Zero-based version number
     * @apiSuccess {String} documents.files.mimetype MIME type
     * @apiSuccess {String} documents.files.create_date Create date (timestamp)
     * @apiSuccess {String[]} suggestions List of search suggestions
     *
     * @apiError (client) ForbiddenError Access denied
     * @apiError (server) SearchError Error searching in documents
     * @apiPermission user
     * @apiVersion 1.5.0
     *
     * @param limit Page limit
     * @param offset Page offset
     * @param sortColumn Sort column
     * @param asc Sorting
     * @param search Search query
     * @param files Files list
     * @return Response
     */
    @GET
    @Path("list")
    public Response list(
            @QueryParam("limit") Integer limit,
            @QueryParam("offset") Integer offset,
            @QueryParam("sort_column") Integer sortColumn,
            @QueryParam("asc") Boolean asc,
            @QueryParam("search") String search,
            @QueryParam("files") Boolean files,

            @QueryParam("search[after]") String searchCreatedAfter,
            @QueryParam("search[before]") String searchCreatedBefore,
            @QueryParam("search[by]") String searchBy,
            @QueryParam("search[full]") String searchFull,
            @QueryParam("search[lang]") String searchLang,
            @QueryParam("search[mime]") String searchMime,
            @QueryParam("search[shared]") Boolean searchShared,
            @QueryParam("search[simple]") String searchSimple,
            @QueryParam("search[tag]") String searchTag,
            @QueryParam("search[nottag]") String searchTagNot,
            @QueryParam("search[title]") String searchTitle,
            @QueryParam("search[uafter]") String searchUpdatedAfter,
            @QueryParam("search[ubefore]") String searchUpdatedBefore,
            @QueryParam("search[searchworkflow]") String searchWorkflow,
            @QueryParam("search[secrecy_level]") String searchSecrecyLevel,
            @QueryParam("search[status]") String searchStatus,
            @QueryParam("search[classification]") String searchClassification
    ) {
        if (!authenticate()) {
            throw new ForbiddenClientException();
        }

        JsonObjectBuilder response = Json.createObjectBuilder();
        JsonArrayBuilder documents = Json.createArrayBuilder();

        TagDao tagDao = new TagDao();
        PaginatedList<DocumentDto> paginatedList = PaginatedLists.create(limit, offset);
        List<String> suggestionList = Lists.newArrayList();
        SortCriteria sortCriteria = new SortCriteria(sortColumn, asc);

        List<TagDto> allTagDtoList = tagDao.findByCriteria(new TagCriteria().setTargetIdList(getTargetIdList(null)), null);

        DocumentCriteria documentCriteria = DocumentSearchCriteriaUtil.parseSearchQuery(search, allTagDtoList);
        if (!StringUtils.isBlank(searchClassification)) {
            searchClassification = resolveClassificationId(searchClassification);
        }
        DocumentSearchCriteriaUtil.addHttpSearchParams(
                documentCriteria,
                searchBy,
                searchCreatedAfter,
                searchCreatedBefore,
                searchFull,
                searchLang,
                searchMime,
                searchShared,
                searchSimple,
                searchTag,
                searchTagNot,
                searchTitle,
                searchUpdatedAfter,
                searchUpdatedBefore,
                searchWorkflow,
                searchSecrecyLevel,
                searchStatus,
                searchClassification,
                allTagDtoList);

        // Apply secrecy level filtering based on current user's clearance
        UserDao userDao = new UserDao();
        User currentUser = userDao.getById(principal.getId());
        com.sismics.docs.core.constant.UserSecrecyLevel userLevel =
                currentUser == null ? com.sismics.docs.core.constant.UserSecrecyLevel.UNCLASSIFIED :
                        com.sismics.docs.core.constant.UserSecrecyLevel.fromString(currentUser.getSecrecyLevel());
        documentCriteria.setUserClearanceLevel(userLevel.getClearanceLevel());
        documentCriteria.setCurrentUserId(principal.getId());
        documentCriteria.setSkipBusinessAccessPolicy(isBusinessAccessBypassUser());

        documentCriteria.setTargetIdList(getTargetIdList(null));
        try {
            AppContext.getInstance().getIndexingHandler().findByCriteria(paginatedList, suggestionList, documentCriteria, sortCriteria);
        } catch (Exception e) {
            throw new ServerException("SearchError", "Error searching in documents", e);
        }

        // Find the files of the documents
        Iterable<String> documentsIds = CollectionUtils.collect(paginatedList.getResultList(), DocumentDto::getId);
        FileDao fileDao = new FileDao();
        List<File> filesList = null;
        Map<String, Long> filesCountByDocument = null;
        if (Boolean.TRUE == files) {
            filesList = fileDao.getByDocumentsIds(documentsIds);
        } else {
            filesCountByDocument = fileDao.countByDocumentsIds(documentsIds);
        }

        for (DocumentDto documentDto : paginatedList.getResultList()) {
            // Get tags accessible by the current user on this document
            List<TagDto> tagDtoList = tagDao.findByCriteria(new TagCriteria()
                    .setTargetIdList(getTargetIdList(null))
                    .setDocumentId(documentDto.getId()), new SortCriteria(1, true));

            Long filesCount;
            Collection<File> filesOfDocument = null;
            if (Boolean.TRUE == files) {
                // Find files matching the document
                filesOfDocument = CollectionUtils.select(filesList, file -> file.getDocumentId().equals(documentDto.getId()));
                filesCount = (long) filesOfDocument.size();
            } else {
                filesCount = filesCountByDocument.getOrDefault(documentDto.getId(), 0L);
            }

            JsonObjectBuilder documentObjectBuilder = createDocumentObjectBuilder(documentDto)
                    .add("active_route", documentDto.isActiveRoute())
                    .add("current_step_name", JsonUtil.nullable(documentDto.getCurrentStepName()))
                    .add("highlight", JsonUtil.nullable(documentDto.getHighlight()))
                    .add("file_count", filesCount)
                    .add("classification_id", JsonUtil.nullable(documentDto.getClassificationId()))
                    .add("classification", JsonUtil.nullable(documentDto.getClassificationId()))
                    .add("doc_no", JsonUtil.nullable(documentDto.getDocNo()))
                    .add("docNo", JsonUtil.nullable(documentDto.getDocNo()))
                    .add("secrecy_level", JsonUtil.nullable(documentDto.getSecrecyLevel()))
                    .add("secrecyLevel", JsonUtil.nullable(documentDto.getSecrecyLevel()))
                    .add("from_unit", JsonUtil.nullable(documentDto.getFromUnit()))
                    .add("fromUnit", JsonUtil.nullable(documentDto.getFromUnit()))
                    .add("doc_date", JsonUtil.nullable(documentDto.getDocTimestamp()))
                    .add("docDate", JsonUtil.nullable(documentDto.getDocTimestamp()))
                    .add("retention", JsonUtil.nullable(documentDto.getRetention()))
                    .add("archive_no", JsonUtil.nullable(documentDto.getArchiveNo()))
                    .add("status", JsonUtil.nullable(documentDto.getStatus()))
                    .add("docStatus", JsonUtil.nullable(documentDto.getStatus()))
                    .add("tags", createTagsArrayBuilder(tagDtoList));

            if (Boolean.TRUE == files) {
                JsonArrayBuilder filesArrayBuilder = Json.createArrayBuilder();
                for (File fileDb : filesOfDocument) {
                    filesArrayBuilder.add(RestUtil.fileToJsonObjectBuilder(fileDb));
                }
                documentObjectBuilder.add("files", filesArrayBuilder);
            }
            documents.add(documentObjectBuilder);
        }

        JsonArrayBuilder suggestions = Json.createArrayBuilder();
        for (String suggestion : suggestionList) {
            suggestions.add(suggestion);
        }

        response.add("total", paginatedList.getResultCount())
                .add("documents", documents)
                .add("suggestions", suggestions);

        return Response.ok().entity(response.build()).build();
    }

    /**
     * Returns all documents.
     *
     * @api {post} /document/list Get documents
     * @apiDescription Get documents exposed as a POST endpoint to allow longer search parameters, see the GET endpoint for the API info
     * @apiName PostDocumentList
     * @apiGroup Document
     * @apiVersion 1.12.0
     *
     * @param limit      Page limit
     * @param offset     Page offset
     * @param sortColumn Sort column
     * @param asc        Sorting
     * @param search     Search query
     * @param files      Files list
     * @return Response
     */
    @POST
    @Path("list")
    public Response listPost(
            @FormParam("limit") Integer limit,
            @FormParam("offset") Integer offset,
            @FormParam("sort_column") Integer sortColumn,
            @FormParam("asc") Boolean asc,
            @FormParam("search") String search,
            @FormParam("files") Boolean files,
            @FormParam("search[after]") String searchCreatedAfter,
            @FormParam("search[before]") String searchCreatedBefore,
            @FormParam("search[by]") String searchBy,
            @FormParam("search[full]") String searchFull,
            @FormParam("search[lang]") String searchLang,
            @FormParam("search[mime]") String searchMime,
            @FormParam("search[shared]") Boolean searchShared,
            @FormParam("search[simple]") String searchSimple,
            @FormParam("search[tag]") String searchTag,
            @FormParam("search[nottag]") String searchTagNot,
            @FormParam("search[title]") String searchTitle,
            @FormParam("search[uafter]") String searchUpdatedAfter,
            @FormParam("search[ubefore]") String searchUpdatedBefore,
            @FormParam("search[searchworkflow]") String searchWorkflow,
            @FormParam("search[secrecy_level]") String searchSecrecyLevel,
            @FormParam("search[status]") String searchStatus,
            @FormParam("search[classification]") String searchClassification
    ) {
        return list(
                limit,
                offset,
                sortColumn,
                asc,
                search,
                files,
                searchCreatedAfter,
                searchCreatedBefore,
                searchBy,
                searchFull,
                searchLang,
                searchMime,
                searchShared,
                searchSimple,
                searchTag,
                searchTagNot,
                searchTitle,
                searchUpdatedAfter,
                searchUpdatedBefore,
                searchWorkflow,
                searchSecrecyLevel,
                searchStatus,
                searchClassification
        );
    }

    /**
     * Creates a new document.
     *
     * @api {put} /document Add a document
     * @apiName PutDocument
     * @apiGroup Document
     * @apiParam {String} title Title
     * @apiParam {String} [description] Description
     * @apiParam {String} [subject] Subject
     * @apiParam {String} [identifier] Identifier
     * @apiParam {String} [publisher] Publisher
     * @apiParam {String} [format] Format
     * @apiParam {String} [source] Source
     * @apiParam {String} [type] Type
     * @apiParam {String} [coverage] Coverage
     * @apiParam {String} [rights] Rights
     * @apiParam {String[]} [tags] List of tags ID
     * @apiParam {String[]} [relations] List of related documents ID
     * @apiParam {String[]} [metadata_id] List of metadata ID
     * @apiParam {String[]} [metadata_value] List of metadata values
     * @apiParam {String} language Language
     * @apiParam {Number} [create_date] Create date (timestamp)
     * @apiSuccess {String} id Document ID
     * @apiError (client) ForbiddenError Access denied
     * @apiError (client) ValidationError Validation error
     * @apiPermission user
     * @apiVersion 1.5.0
     *
     * @param title Title
     * @param description Description
     * @param subject Subject
     * @param identifier Identifier
     * @param publisher Publisher
     * @param format Format
     * @param source Source
     * @param type Type
     * @param coverage Coverage
     * @param rights Rights
     * @param tagList Tags
     * @param relationList Relations
     * @param metadataIdList Metadata ID list
     * @param metadataValueList Metadata value list
     * @param language Language
     * @param createDateStr Creation date
     * @return Response
     */
    @PUT
    @com.sismics.docs.rest.annotation.RequireAdminType({"ARCHIVE_ADMIN"})
    public Response add(
            @FormParam("title") String title,
            @FormParam("description") String description,
            @FormParam("subject") String subject,
            @FormParam("identifier") String identifier,
            @FormParam("publisher") String publisher,
            @FormParam("format") String format,
            @FormParam("source") String source,
            @FormParam("type") String type,
            @FormParam("coverage") String coverage,
            @FormParam("rights") String rights,
            @FormParam("tags") List<String> tagList,
            @FormParam("relations") List<String> relationList,
            @FormParam("metadata_id") List<String> metadataIdList,
            @FormParam("metadata_value") List<String> metadataValueList,
            @FormParam("language") String language,
            @FormParam("create_date") String createDateStr,
            @FormParam("classification_id") String classificationId,
            @FormParam("secrecy_level") String secrecyLevel,
            @FormParam("urgency") String urgency,
            @FormParam("doc_no") String docNo,
            @FormParam("from_unit") String fromUnit,
            @FormParam("handler_dept_id") String handlerDeptId,
            @FormParam("handler_user_id") String handlerUserId,
            @FormParam("doc_date") String docDateStr,
            @FormParam("retention") String retention,
            @FormParam("archive_no") String archiveNo,
            @FormParam("status") String status,
            @FormParam("restricted_usernames") String restrictedUsernames) {
        if (!authenticate()) {
            throw new ForbiddenClientException();
        }

        // Validate input data
        title = ValidationUtil.validateLength(title, "title", 1, 100, false);
        language = ValidationUtil.validateLength(language, "language", 3, 7, false);
        description = ValidationUtil.validateLength(description, "description", 0, 4000, true);
        subject = ValidationUtil.validateLength(subject, "subject", 0, 500, true);
        identifier = ValidationUtil.validateLength(identifier, "identifier", 0, 500, true);
        publisher = ValidationUtil.validateLength(publisher, "publisher", 0, 500, true);
        format = ValidationUtil.validateLength(format, "format", 0, 500, true);
        source = ValidationUtil.validateLength(source, "source", 0, 500, true);
        type = ValidationUtil.validateLength(type, "type", 0, 100, true);
        coverage = ValidationUtil.validateLength(coverage, "coverage", 0, 100, true);
        rights = ValidationUtil.validateLength(rights, "rights", 0, 100, true);
        classificationId = ValidationUtil.validateLength(classificationId, "classification_id", 0, 36, true);
        if (classificationId != null && !classificationId.isEmpty()) {
            classificationId = resolveClassificationId(classificationId);
        }
        secrecyLevel = ValidationUtil.validateLength(secrecyLevel, "secrecy_level", 0, 20, true);
        urgency = ValidationUtil.validateLength(urgency, "urgency", 0, 20, true);
        docNo = ValidationUtil.validateLength(docNo, "doc_no", 0, 100, true);
        fromUnit = ValidationUtil.validateLength(fromUnit, "from_unit", 0, 200, true);
        handlerDeptId = ValidationUtil.validateLength(handlerDeptId, "handler_dept_id", 0, 36, true);
        handlerUserId = ValidationUtil.validateLength(handlerUserId, "handler_user_id", 0, 36, true);
        retention = ValidationUtil.validateLength(retention, "retention", 0, 20, true);
        archiveNo = ValidationUtil.validateLength(archiveNo, "archive_no", 0, 100, true);
        status = ValidationUtil.validateLength(status, "status", 0, 20, true);
        secrecyLevel = validateSecrecyLevel(secrecyLevel, true);
        urgency = validateEnumValue(urgency, "urgency", URGENCY_VALUES, true);
        status = validateEnumValue(status, "status", STATUS_VALUES, true);
        Date docDate = ValidationUtil.validateDate(docDateStr, "doc_date", true);
        validateNotFuture(docDate, "doc_date");
        if (!Constants.SUPPORTED_LANGUAGES.contains(language)) {
            throw new ClientException("ValidationError", MessageFormat.format("{0} is not a supported language", language));
        }

        // Check user's secrecy level clearance for document creation
        checkSecrecyLevelPermission(secrecyLevel);
        if (StringUtils.isBlank(description)) {
            description = buildDefaultOfficialContent(title, docNo, secrecyLevel, status, fromUnit, retention);
        }

        // Create the document
        Document document = new Document();
        document.setUserId(principal.getId());
        document.setTitle(title);
        document.setDescription(description);
        document.setSubject(subject);
        document.setIdentifier(identifier);
        document.setPublisher(publisher);
        document.setFormat(format);
        document.setSource(source);
        document.setType(type);
        document.setCoverage(coverage);
        document.setRights(rights);
        document.setClassificationId(classificationId);
        document.setSecrecyLevel(secrecyLevel);
        document.setUrgency(urgency);
        if (docNo == null && classificationId != null) {
            docNo = DocumentNoUtil.generateDocumentNo(classificationId);
        }
        document.setDocNo(docNo);
        document.setFromUnit(fromUnit);
        document.setHandlerDeptId(handlerDeptId);
        document.setHandlerUserId(handlerUserId);
        document.setRetention(retention);
        document.setArchiveNo(archiveNo);
        document.setStatus(status);
        if (docDate != null) {
            document.setDocDate(docDate);
        }
        document.setLanguage(language);
        document.setCreateDate(new Date());

        // Save the document, create the base ACLs
        document = DocumentUtil.createDocument(document, principal.getId());

        // Update tags
        updateTagList(document.getId(), tagList);

        // Update relations
        updateRelationList(document.getId(), relationList);

        // Update custom metadata
        try {
            MetadataUtil.updateMetadata(document.getId(), metadataIdList, metadataValueList);
        } catch (Exception e) {
            throw new ClientException("ValidationError", e.getMessage());
        }
        updateDocumentScope(document.getId(), restrictedUsernames);

        // Raise a document created event
        DocumentCreatedAsyncEvent documentCreatedAsyncEvent = new DocumentCreatedAsyncEvent();
        documentCreatedAsyncEvent.setUserId(principal.getId());
        documentCreatedAsyncEvent.setDocumentId(document.getId());
        ThreadLocalContext.get().addAsyncEvent(documentCreatedAsyncEvent);

        JsonObjectBuilder response = Json.createObjectBuilder()
                .add("id", document.getId());
        return Response.ok().entity(response.build()).build();
    }

    /**
     * Updates the document.
     *
     * @api {post} /document/:id Update a document
     * @apiName PostDocument
     * @apiGroup Document
     * @apiParam {String} id ID
     * @apiParam {String} title Title
     * @apiParam {String} [description] Description
     * @apiParam {String} [subject] Subject
     * @apiParam {String} [identifier] Identifier
     * @apiParam {String} [publisher] Publisher
     * @apiParam {String} [format] Format
     * @apiParam {String} [source] Source
     * @apiParam {String} [type] Type
     * @apiParam {String} [coverage] Coverage
     * @apiParam {String} [rights] Rights
     * @apiParam {String[]} [tags] List of tags ID
     * @apiParam {String[]} [relations] List of related documents ID
     * @apiParam {String[]} [metadata_id] List of metadata ID
     * @apiParam {String[]} [metadata_value] List of metadata values
     * @apiParam {String} [language] Language
     * @apiParam {Number} [create_date] Create date (timestamp)
     * @apiSuccess {String} id Document ID
     * @apiError (client) ForbiddenError Access denied or document not writable
     * @apiError (client) ValidationError Validation error
     * @apiError (client) NotFound Document not found
     * @apiPermission user
     * @apiVersion 1.5.0
     *
     * @param title Title
     * @param description Description
     * @return Response
     */
    @POST
    @Path("{id: [a-z0-9\\-]+}")
    @com.sismics.docs.rest.annotation.RequireAdminType({"ARCHIVE_ADMIN"})
    public Response update(
            @PathParam("id") String id,
            @FormParam("title") String title,
            @FormParam("description") String description,
            @FormParam("subject") String subject,
            @FormParam("identifier") String identifier,
            @FormParam("publisher") String publisher,
            @FormParam("format") String format,
            @FormParam("source") String source,
            @FormParam("type") String type,
            @FormParam("coverage") String coverage,
            @FormParam("rights") String rights,
            @FormParam("tags") List<String> tagList,
            @FormParam("relations") List<String> relationList,
            @FormParam("metadata_id") List<String> metadataIdList,
            @FormParam("metadata_value") List<String> metadataValueList,
            @FormParam("language") String language,
            @FormParam("create_date") String createDateStr,
            @FormParam("classification_id") String classificationId,
            @FormParam("secrecy_level") String secrecyLevel,
            @FormParam("urgency") String urgency,
            @FormParam("doc_no") String docNo,
            @FormParam("from_unit") String fromUnit,
            @FormParam("handler_dept_id") String handlerDeptId,
            @FormParam("handler_user_id") String handlerUserId,
            @FormParam("doc_date") String docDateStr,
            @FormParam("retention") String retention,
            @FormParam("archive_no") String archiveNo,
            @FormParam("status") String status,
            @FormParam("restricted_usernames") String restrictedUsernames) {
        if (!authenticate()) {
            throw new ForbiddenClientException();
        }

        // Validate input data
        title = ValidationUtil.validateLength(title, "title", 1, 100, true);
        language = ValidationUtil.validateLength(language, "language", 3, 7, true);
        description = ValidationUtil.validateLength(description, "description", 0, 4000, true);
        subject = ValidationUtil.validateLength(subject, "subject", 0, 500, true);
        identifier = ValidationUtil.validateLength(identifier, "identifier", 0, 500, true);
        publisher = ValidationUtil.validateLength(publisher, "publisher", 0, 500, true);
        format = ValidationUtil.validateLength(format, "format", 0, 500, true);
        source = ValidationUtil.validateLength(source, "source", 0, 500, true);
        type = ValidationUtil.validateLength(type, "type", 0, 100, true);
        coverage = ValidationUtil.validateLength(coverage, "coverage", 0, 100, true);
        rights = ValidationUtil.validateLength(rights, "rights", 0, 100, true);
        classificationId = ValidationUtil.validateLength(classificationId, "classification_id", 0, 36, true);
        if (classificationId != null && !classificationId.isEmpty()) {
            classificationId = resolveClassificationId(classificationId);
        }
        secrecyLevel = ValidationUtil.validateLength(secrecyLevel, "secrecy_level", 0, 20, true);
        urgency = ValidationUtil.validateLength(urgency, "urgency", 0, 20, true);
        docNo = ValidationUtil.validateLength(docNo, "doc_no", 0, 100, true);
        fromUnit = ValidationUtil.validateLength(fromUnit, "from_unit", 0, 200, true);
        handlerDeptId = ValidationUtil.validateLength(handlerDeptId, "handler_dept_id", 0, 36, true);
        handlerUserId = ValidationUtil.validateLength(handlerUserId, "handler_user_id", 0, 36, true);
        retention = ValidationUtil.validateLength(retention, "retention", 0, 20, true);
        archiveNo = ValidationUtil.validateLength(archiveNo, "archive_no", 0, 100, true);
        status = ValidationUtil.validateLength(status, "status", 0, 20, true);
        secrecyLevel = validateSecrecyLevel(secrecyLevel, true);
        urgency = validateEnumValue(urgency, "urgency", URGENCY_VALUES, true);
        status = validateEnumValue(status, "status", STATUS_VALUES, true);
        Date docDate = ValidationUtil.validateDate(docDateStr, "doc_date", true);
        validateNotFuture(docDate, "doc_date");
        if (language != null && !Constants.SUPPORTED_LANGUAGES.contains(language)) {
            throw new ClientException("ValidationError", MessageFormat.format("{0} is not a supported language", language));
        }

        // Check write permission
        AclDao aclDao = new AclDao();
        if (!aclDao.checkPermission(id, PermType.WRITE, getTargetIdList(null))) {
            throw new ForbiddenClientException();
        }

        // Get the document
        DocumentDao documentDao = new DocumentDao();
        Document document = documentDao.getById(id);
        if (document == null) {
            throw new NotFoundException();
        }
        checkDocumentWritableLock(document);

        // Update the document (only update fields that are provided)
        if (title != null) {
            document.setTitle(title);
        }
        if (description != null) {
            document.setDescription(description);
        }
        if (subject != null) {
            document.setSubject(subject);
        }
        if (identifier != null) {
            document.setIdentifier(identifier);
        }
        if (publisher != null) {
            document.setPublisher(publisher);
        }
        if (format != null) {
            document.setFormat(format);
        }
        if (source != null) {
            document.setSource(source);
        }
        if (type != null) {
            document.setType(type);
        }
        if (coverage != null) {
            document.setCoverage(coverage);
        }
        if (rights != null) {
            document.setRights(rights);
        }
        if (classificationId != null) {
            document.setClassificationId(classificationId);
        }
        if (secrecyLevel != null) {
            document.setSecrecyLevel(secrecyLevel);
        }
        if (urgency != null) {
            document.setUrgency(urgency);
        }
        if (docNo != null) {
            document.setDocNo(docNo);
        }
        if (fromUnit != null) {
            document.setFromUnit(fromUnit);
        }
        if (handlerDeptId != null) {
            document.setHandlerDeptId(handlerDeptId);
        }
        if (handlerUserId != null) {
            document.setHandlerUserId(handlerUserId);
        }
        if (retention != null) {
            document.setRetention(retention);
        }
        if (archiveNo != null) {
            document.setArchiveNo(archiveNo);
        }
        if (status != null) {
            document.setStatus(status);
        }
        if (docDate != null) {
            document.setDocDate(docDate);
        }
        if (language != null) {
            document.setLanguage(language);
        }

        // Check user's secrecy level clearance if updating secrecy level
        if (secrecyLevel != null) {
            checkSecrecyLevelPermission(secrecyLevel);
        }

        documentDao.update(document, principal.getId());
        recordDocumentAccess(id, "MODIFY");

        // Update tags
        updateTagList(id, tagList);

        // Update relations
        updateRelationList(id, relationList);

        // Update custom metadata
        try {
            MetadataUtil.updateMetadata(document.getId(), metadataIdList, metadataValueList);
        } catch (Exception e) {
            throw new ClientException("ValidationError", e.getMessage());
        }
        if (restrictedUsernames != null) {
            updateDocumentScope(document.getId(), restrictedUsernames);
        }

        // Raise a document updated event
        DocumentUpdatedAsyncEvent documentUpdatedAsyncEvent = new DocumentUpdatedAsyncEvent();
        documentUpdatedAsyncEvent.setUserId(principal.getId());
        documentUpdatedAsyncEvent.setDocumentId(id);
        ThreadLocalContext.get().addAsyncEvent(documentUpdatedAsyncEvent);

        JsonObjectBuilder response = Json.createObjectBuilder()
                .add("id", id);
        return Response.ok().entity(response.build()).build();
    }

    /**
     * Transition document status to REVIEWING (收文登记/提交审核).
     *
     * @param id Document ID
     * @return Response
     */
    @POST
    @Path("{id: [a-z0-9\\-]+}/submit")
    public Response submit(@PathParam("id") String id) {
        return transitionStatus(id, "REVIEWING");
    }

    /**
     * Transition document status to APPROVED (审批通过).
     *
     * @param id Document ID
     * @return Response
     */
    @POST
    @Path("{id: [a-z0-9\\-]+}/approve")
    public Response approve(@PathParam("id") String id) {
        return transitionStatus(id, "APPROVED");
    }

    /**
     * Transition document status to ISSUED (发文签发).
     *
     * @param id Document ID
     * @return Response
     */
    @POST
    @Path("{id: [a-z0-9\\-]+}/issue")
    public Response issue(@PathParam("id") String id) {
        return transitionStatus(id, "ISSUED");
    }

    /**
     * Transition document status to ARCHIVED (归档).
     *
     * @param id Document ID
     * @return Response
     */
    @POST
    @Path("{id: [a-z0-9\\-]+}/archive")
    @com.sismics.docs.rest.annotation.RequireAdminType({"ARCHIVE_ADMIN"})
    public Response archive(@PathParam("id") String id) {
        return transitionStatus(id, "ARCHIVED");
    }

    /**
     * Transition document status to REJECTED (退回/驳回).
     *
     * @param id Document ID
     * @return Response
     */
    @POST
    @Path("{id: [a-z0-9\\-]+}/reject")
    public Response reject(@PathParam("id") String id) {
        return transitionStatus(id, "REJECTED");
    }

    /**
     * Helper method to transition document status.
     *
     * @param id Document ID
     * @param newStatus New status
     * @return Response
     */
    private Response transitionStatus(String id, String newStatus) {
        if (!authenticate()) {
            throw new ForbiddenClientException();
        }

        // Check write permission
        AclDao aclDao = new AclDao();
        if (!aclDao.checkPermission(id, PermType.WRITE, getTargetIdList(null))) {
            throw new ForbiddenClientException();
        }

        DocumentDao documentDao = new DocumentDao();
        Document document = documentDao.getById(id);
        if (document == null) {
            throw new NotFoundException();
        }
        checkDocumentWritableLock(document);
        validateEnumValue(newStatus, "status", STATUS_VALUES, false);

        document.setStatus(newStatus);
        documentDao.update(document, principal.getId());
        recordDocumentAccess(id, "MODIFY");

        JsonObjectBuilder response = Json.createObjectBuilder()
                .add("id", id)
                .add("status", newStatus);
        return Response.ok().entity(response.build()).build();
    }

    /**
     * Check if the current user's secrecy clearance level allows creating/updating a document with the given secrecy level.
     *
     * @param docSecrecyLevel Document secrecy level
     */
    private void checkSecrecyLevelPermission(String docSecrecyLevel) {
        if (docSecrecyLevel == null) {
            return;
        }
        validateSecrecyLevel(docSecrecyLevel, false);
        UserDao userDao = new UserDao();
        User currentUser = userDao.getById(principal.getId());
        if (currentUser == null) {
            throw new ForbiddenClientException();
        }
        if (currentUser.getSecrecyLevel() == null) {
            SecrecyLevel documentLevel = SecrecyLevel.fromString(docSecrecyLevel);
            if (documentLevel == SecrecyLevel.PUBLIC ||
                documentLevel == SecrecyLevel.INTERNAL) {
                return;
            }
            throw new ForbiddenClientException();
        }
        UserSecrecyLevel userLevel =
                UserSecrecyLevel.fromString(currentUser.getSecrecyLevel());
        SecrecyLevel documentLevel =
                SecrecyLevel.fromString(docSecrecyLevel);
        if (!userLevel.canAccess(documentLevel)) {
            throw new ForbiddenClientException();
        }
    }

    /**
     * Check read access against document secrecy level.
     *
     * @param documentDto Document DTO
     */
    private void checkDocumentSecrecyAccess(DocumentDto documentDto) {
        if (documentDto == null || documentDto.getSecrecyLevel() == null) {
            return;
        }

        validateSecrecyLevel(documentDto.getSecrecyLevel(), false);
        SecrecyLevel documentLevel = SecrecyLevel.fromString(documentDto.getSecrecyLevel());
        if (principal.isAnonymous()) {
            if (documentLevel != SecrecyLevel.PUBLIC) {
                throw new ForbiddenClientException();
            }
            return;
        }

        User currentUser = new UserDao().getById(principal.getId());
        UserSecrecyLevel userLevel = currentUser == null ?
                UserSecrecyLevel.UNCLASSIFIED :
                UserSecrecyLevel.fromString(currentUser.getSecrecyLevel());
        if (!userLevel.canAccess(documentLevel)) {
            throw new ForbiddenClientException();
        }
    }

    /**
     * Check that a checked out document is only modified by the checkout owner.
     *
     * @param document Document
     */
    private void checkDocumentWritableLock(Document document) {
        if (document != null && document.getCheckoutUserId() != null && !document.getCheckoutUserId().equals(principal.getId())) {
            throw new ClientException("DocumentCheckedOut", "Document is checked out by another user");
        }
    }

    /**
     * Validate an optional enum-like field.
     */
    private String validateEnumValue(String value, String name, List<String> allowedValues, boolean nullable) {
        if (StringUtils.isBlank(value)) {
            if (nullable) {
                return null;
            }
            throw new ClientException("ValidationError", MessageFormat.format("{0} is required", name));
        }

        String normalized = value.toUpperCase();
        if (!allowedValues.contains(normalized)) {
            throw new ClientException("ValidationError", MessageFormat.format("{0} is invalid", name));
        }
        return normalized;
    }

    /**
     * Validate a secrecy level.
     */
    private String validateSecrecyLevel(String value, boolean nullable) {
        if (StringUtils.isBlank(value)) {
            if (nullable) {
                return null;
            }
            throw new ClientException("ValidationError", "secrecy_level is required");
        }

        try {
            return SecrecyLevel.valueOf(value.toUpperCase()).name();
        } catch (IllegalArgumentException e) {
            throw new ClientException("ValidationError", "secrecy_level is invalid");
        }
    }

    /**
     * Validate that a document date is not in the future.
     */
    private void validateNotFuture(Date date, String name) {
        if (date != null && date.after(new Date())) {
            throw new ClientException("ValidationError", name + " cannot be in the future");
        }
    }

    /**
     * Build a readable official document body when the user only submits metadata.
     */
    private String buildDefaultOfficialContent(String title, String docNo, String secrecyLevel, String status, String fromUnit, String retention) {
        return "【公文正文】" + title + "\n"
                + "文号：" + (StringUtils.isBlank(docNo) ? "待生成" : docNo) + "\n"
                + "密级：" + (StringUtils.isBlank(secrecyLevel) ? "内部" : secrecyLevel) + "；状态：" + (StringUtils.isBlank(status) ? "拟稿" : status) + "\n"
                + "来文/责任单位：" + (StringUtils.isBlank(fromUnit) ? "本单位" : fromUnit) + "\n"
                + "保管期限：" + (StringUtils.isBlank(retention) ? "按分类规则执行" : retention) + "\n\n"
                + "一、事项概述\n"
                + "本公文由机关事业单位电子公文管理系统提交，主要用于记录办理事项、责任部门、办理过程和归档要求。\n\n"
                + "二、办理要求\n"
                + "请相关人员按权限进行查阅、下载、流转和归档，系统将自动保留阅读、下载、版本更迭等使用记录。\n\n"
                + "三、归档说明\n"
                + "公文办结后应根据密级、类型和保管期限纳入公文库分类管理，便于后续逐级检索、统计和审计。";
    }

    /**
     * Get Chinese usage action name.
     */
    private String getUsageTypeName(String type) {
        if ("READ".equals(type)) {
            return "查看";
        }
        if ("DOWNLOAD".equals(type)) {
            return "下载";
        }
        if ("UPLOAD".equals(type)) {
            return "上传";
        }
        if ("MODIFY".equals(type)) {
            return "修改";
        }
        if ("VERSION_UPDATE".equals(type)) {
            return "上传新版本";
        }
        return StringUtils.defaultIfBlank(type, "未知操作");
    }

    /**
     * Update special read/download scope for a document.
     */
    private void updateDocumentScope(String documentId, String restrictedUsernames) {
        var em = ThreadLocalContext.get().getEntityManager();
        Date now = new Date();
        em.createNativeQuery("update T_DOCUMENT_SCOPE set DSC_DELETEDATE_D = :now where DSC_IDDOCUMENT_C = :documentId and DSC_DELETEDATE_D is null")
                .setParameter("now", now)
                .setParameter("documentId", documentId)
                .executeUpdate();

        if (StringUtils.isBlank(restrictedUsernames)) {
            return;
        }

        Set<String> usernameSet = new HashSet<>();
        for (String username : restrictedUsernames.split("[,，;；\\s]+")) {
            if (!StringUtils.isBlank(username)) {
                usernameSet.add(username.trim());
            }
        }

        for (String username : usernameSet) {
            List<?> userIds = em.createNativeQuery("select USE_ID_C from T_USER where USE_USERNAME_C = :username and USE_DELETEDATE_D is null")
                    .setParameter("username", username)
                    .getResultList();
            if (userIds.isEmpty()) {
                throw new ClientException("ValidationError", "限定阅读人员不存在：" + username);
            }
            em.createNativeQuery("insert into T_DOCUMENT_SCOPE (DSC_ID_C, DSC_IDDOCUMENT_C, DSC_TARGETID_C, DSC_TARGETTYPE_C, DSC_CREATEDATE_D) values (:id, :documentId, :targetId, 'USER', :createDate)")
                    .setParameter("id", UUID.randomUUID().toString())
                    .setParameter("documentId", documentId)
                    .setParameter("targetId", userIds.get(0))
                    .setParameter("createDate", now)
                    .executeUpdate();
        }
    }

    /**
     * Return special read/download usernames for form display.
     */
    private String getRestrictedUsernames(String documentId) {
        var em = ThreadLocalContext.get().getEntityManager();
        @SuppressWarnings("unchecked")
        List<String> usernames = em.createNativeQuery("select u.USE_USERNAME_C from T_DOCUMENT_SCOPE sc join T_USER u on u.USE_ID_C = sc.DSC_TARGETID_C where sc.DSC_IDDOCUMENT_C = :documentId and sc.DSC_DELETEDATE_D is null order by u.USE_USERNAME_C")
                .setParameter("documentId", documentId)
                .getResultList();
        return String.join(",", usernames);
    }

    /**
     * Resolve classification ID from code or return as-is if it's already an ID.
     * Creates classification if not found for predefined codes.
     *
     * @param classificationCodeOrId Classification code or ID
     * @return Classification ID
     */
    private String resolveClassificationId(String classificationCodeOrId) {
        try {
            UUID.fromString(classificationCodeOrId);
            return classificationCodeOrId;
        } catch (IllegalArgumentException e) {
        }

        com.sismics.docs.core.dao.DocumentClassificationDao classificationDao =
                new com.sismics.docs.core.dao.DocumentClassificationDao();
        List<com.sismics.docs.core.model.jpa.DocumentClassification> classifications =
                classificationDao.findAll();

        for (com.sismics.docs.core.model.jpa.DocumentClassification classification : classifications) {
            if (classificationCodeOrId.equals(classification.getId()) ||
                    classificationCodeOrId.equals(classification.getCode())) {
                return classification.getId();
            }
        }

        String[] predefinedCodes = {
            "RECEIVE", "SEND", "MINUTES", "NOTICE", "REPORT", "REQUEST", "INTERNAL"
        };
        String[] predefinedNames = {
            "收文", "发文", "会议纪要", "通知公告", "工作报告", "请示报告", "内部文件"
        };

        for (int i = 0; i < predefinedCodes.length; i++) {
            if (classificationCodeOrId.equals(predefinedCodes[i])) {
                com.sismics.docs.core.model.jpa.DocumentClassification newClassification =
                        new com.sismics.docs.core.model.jpa.DocumentClassification();
                newClassification.setName(predefinedNames[i]);
                newClassification.setCode(predefinedCodes[i]);
                newClassification.setSortOrder(classifications.size());
                return classificationDao.create(newClassification);
            }
        }

        return null;
    }

    /**
     * Update document secrecy level (only SecurityAdmin with classifier privilege).
     *
     * @api {post} /document/:id/secrecy Update document secrecy level
     * @apiName PostDocumentSecrecy
     * @apiGroup Document
     * @apiParam {String} id Document ID
     * @apiParam {String} secrecy_level New secrecy level
     * @apiPermission security_admin
     * @apiSuccess {String} status Status OK
     * @apiError (client) ForbiddenError Access denied
     * @apiError (client) ClientException Not a classifier / Document not found
     * @apiVersion 1.12.0
     *
     * @param id Document ID
     * @param secrecyLevelParam New secrecy level
     * @return Response
     */
    @POST
    @Path("{id: [a-z0-9\\-]+}/secrecy")
    @com.sismics.docs.rest.annotation.RequireAdminType({"SECURITY_ADMIN"})
    public Response updateSecrecy(
            @PathParam("id") String id,
            @FormParam("secrecy_level") String secrecyLevelParam) {
        if (!authenticate()) {
            throw new ForbiddenClientException();
        }

        secrecyLevelParam = ValidationUtil.validateLength(secrecyLevelParam, "secrecy_level", 1, 20, false);
        secrecyLevelParam = validateSecrecyLevel(secrecyLevelParam, false);

        AclDao aclDao = new AclDao();
        if (!aclDao.checkPermission(id, PermType.WRITE, getTargetIdList(null))) {
            throw new ForbiddenClientException();
        }

        DocumentDao documentDao = new DocumentDao();
        Document document = documentDao.getById(id);
        if (document == null) {
            throw new NotFoundException();
        }
        checkDocumentWritableLock(document);

        // Check that the user is a classifier
        UserDao userDao = new UserDao();
        User currentUser = userDao.getById(principal.getId());
        if (currentUser == null || !currentUser.isClassifier()) {
            throw new ClientException("NotClassifier", "Only classifiers can change document secrecy level");
        }

        // Verify clearance level
        checkSecrecyLevelPermission(secrecyLevelParam);

        String oldLevel = document.getSecrecyLevel();
        document.setSecrecyLevel(secrecyLevelParam);
        documentDao.update(document, principal.getId());

        // Audit log for secrecy change
        AuditLogUtil.log(principal.getId(), principal.getName(), request.getRemoteAddr(),
                "SECRECY_CHANGE", id,
                "Secrecy level changed from [" + oldLevel + "] to [" + secrecyLevelParam + "]");

        JsonObjectBuilder response = Json.createObjectBuilder()
                .add("status", "ok");
        return Response.ok().entity(response.build()).build();
    }

    /**
     * List activity logs for a readable document.
     *
     * @param id Document ID
     * @param offset Offset
     * @param limit Limit
     * @return Response
     */
    @GET
    @Path("{id: [a-z0-9\\-]+}/activity")
    public Response listDocumentActivity(
            @PathParam("id") String id,
            @QueryParam("offset") @DefaultValue("0") int offset,
            @QueryParam("limit") @DefaultValue("20") int limit) {
        if (!authenticate()) {
            throw new ForbiddenClientException();
        }

        DocumentDao documentDao = new DocumentDao();
        DocumentDto documentDto = documentDao.getDocument(id, PermType.READ, getTargetIdList(null));
        if (documentDto == null) {
            throw new NotFoundException();
        }
        checkGovernmentDocumentReadAccess(documentDto);

        com.sismics.docs.core.dao.AuditLogDao auditLogDao = new com.sismics.docs.core.dao.AuditLogDao();
        long count = auditLogDao.count(null, id, null, null, null);
        List<com.sismics.docs.core.dao.dto.AuditLogDto> logList =
                auditLogDao.findAll(null, id, null, null, null, offset, limit);

        JsonArrayBuilder logs = Json.createArrayBuilder();
        for (com.sismics.docs.core.dao.dto.AuditLogDto log : logList) {
            logs.add(Json.createObjectBuilder()
                    .add("id", log.getId())
                    .add("username", log.getUsername())
                    .add("action", log.getAction())
                    .add("target_id", JsonUtil.nullable(log.getTargetId()))
                    .add("detail", JsonUtil.nullable(log.getDetail()))
                    .add("client_ip", JsonUtil.nullable(log.getClientIp()))
                    .add("create_date", log.getCreateTimestamp()));
        }

        JsonObjectBuilder response = Json.createObjectBuilder()
                .add("total", count)
                .add("logs", logs);
        return Response.ok().entity(response.build()).build();
    }

    /**
     * List readable usage records for a document.
     *
     * @param id Document ID
     * @param offset Offset
     * @param limit Limit
     * @return Response
     */
    @GET
    @Path("{id: [a-z0-9\\-]+}/usage")
    public Response listDocumentUsage(
            @PathParam("id") String id,
            @QueryParam("offset") @DefaultValue("0") int offset,
            @QueryParam("limit") @DefaultValue("50") int limit) {
        if (!authenticate()) {
            throw new ForbiddenClientException();
        }

        DocumentDao documentDao = new DocumentDao();
        DocumentDto documentDto = documentDao.getDocument(id, PermType.READ, getTargetIdList(null));
        if (documentDto == null) {
            throw new NotFoundException();
        }
        checkGovernmentDocumentReadAccess(documentDto);

        var em = ThreadLocalContext.get().getEntityManager();
        Number total = (Number) em.createNativeQuery("select count(*) from T_DOCUMENT_ACCESS where DAC_IDDOCUMENT_C = :id")
                .setParameter("id", id)
                .getSingleResult();
        Number readCount = (Number) em.createNativeQuery("select count(*) from T_DOCUMENT_ACCESS where DAC_IDDOCUMENT_C = :id and DAC_TYPE_C = 'READ'")
                .setParameter("id", id)
                .getSingleResult();
        Number downloadCount = (Number) em.createNativeQuery("select count(*) from T_DOCUMENT_ACCESS where DAC_IDDOCUMENT_C = :id and DAC_TYPE_C = 'DOWNLOAD'")
                .setParameter("id", id)
                .getSingleResult();
        Number uploadCount = (Number) em.createNativeQuery("select count(*) from T_DOCUMENT_ACCESS where DAC_IDDOCUMENT_C = :id and DAC_TYPE_C in ('UPLOAD', 'VERSION_UPDATE')")
                .setParameter("id", id)
                .getSingleResult();
        Number modifyCount = (Number) em.createNativeQuery("select count(*) from T_DOCUMENT_ACCESS where DAC_IDDOCUMENT_C = :id and DAC_TYPE_C = 'MODIFY'")
                .setParameter("id", id)
                .getSingleResult();

        @SuppressWarnings("unchecked")
        List<Object[]> usageList = em.createNativeQuery("select dac.DAC_TYPE_C, dac.DAC_CREATEDATE_D, dac.DAC_IP_C, u.USE_USERNAME_C, u.USE_REALNAME_C " +
                        "from T_DOCUMENT_ACCESS dac " +
                        "left join T_USER u on u.USE_ID_C = dac.DAC_IDUSER_C " +
                        "where dac.DAC_IDDOCUMENT_C = :id " +
                        "order by dac.DAC_CREATEDATE_D desc")
                .setParameter("id", id)
                .setFirstResult(Math.max(offset, 0))
                .setMaxResults(Math.min(Math.max(limit, 1), 200))
                .getResultList();

        JsonArrayBuilder usage = Json.createArrayBuilder();
        for (Object[] item : usageList) {
            String type = (String) item[0];
            Date createDate = (Date) item[1];
            String ip = (String) item[2];
            String username = (String) item[3];
            String realName = (String) item[4];
            usage.add(Json.createObjectBuilder()
                    .add("type", type)
                    .add("type_name", getUsageTypeName(type))
                    .add("create_date", createDate.getTime())
                    .add("client_ip", JsonUtil.nullable(ip))
                    .add("username", JsonUtil.nullable(username))
                    .add("display_name", JsonUtil.nullable(StringUtils.isBlank(realName) ? username : realName)));
        }

        JsonObjectBuilder response = Json.createObjectBuilder()
                .add("total", total.longValue())
                .add("read_count", readCount.longValue())
                .add("download_count", downloadCount.longValue())
                .add("upload_count", uploadCount.longValue())
                .add("modify_count", modifyCount.longValue())
                .add("usage", usage);
        return Response.ok().entity(response.build()).build();
    }

    /**
     * List audit logs (only AuditAdmin).
     *
     * @api {get} /document/audit List audit logs
     * @apiName GetDocumentAudit
     * @apiGroup Document
     * @apiParam {String} action Filter by action type
     * @apiParam {String} targetId Filter by target ID
     * @apiParam {String} userId Filter by user ID
     * @apiParam {Number} startDate Start timestamp
     * @apiParam {Number} endDate End timestamp
     * @apiParam {Number} offset Offset
     * @apiParam {Number} limit Limit
     * @apiPermission audit_admin
     * @apiSuccess {Number} total Total count
     * @apiSuccess {Object[]} logs Audit log list
     * @apiVersion 1.12.0
     */
    @GET
    @Path("audit")
    @com.sismics.docs.rest.annotation.RequireAdminType({"AUDIT_ADMIN"})
    public Response listAuditLog(
            @QueryParam("action") String action,
            @QueryParam("targetId") String targetId,
            @QueryParam("userId") String userId,
            @QueryParam("startDate") Long startDateParam,
            @QueryParam("endDate") Long endDateParam,
            @QueryParam("offset") @DefaultValue("0") int offset,
            @QueryParam("limit") @DefaultValue("20") int limit) {
        if (!authenticate()) {
            throw new ForbiddenClientException();
        }

        Date startDate = startDateParam != null ? new Date(startDateParam) : null;
        Date endDate = endDateParam != null ? new Date(endDateParam) : null;

        com.sismics.docs.core.dao.AuditLogDao auditLogDao = new com.sismics.docs.core.dao.AuditLogDao();
        long count = auditLogDao.count(action, targetId, userId, startDate, endDate);
        List<com.sismics.docs.core.dao.dto.AuditLogDto> logList =
                auditLogDao.findAll(action, targetId, userId, startDate, endDate, offset, limit);

        JsonArrayBuilder logs = Json.createArrayBuilder();
        for (com.sismics.docs.core.dao.dto.AuditLogDto log : logList) {
            logs.add(Json.createObjectBuilder()
                    .add("id", log.getId())
                    .add("username", log.getUsername())
                    .add("action", log.getAction())
                    .add("target_id", JsonUtil.nullable(log.getTargetId()))
                    .add("detail", JsonUtil.nullable(log.getDetail()))
                    .add("client_ip", JsonUtil.nullable(log.getClientIp()))
                    .add("create_date", log.getCreateTimestamp()));
        }

        JsonObjectBuilder response = Json.createObjectBuilder()
                .add("total", count)
                .add("logs", logs);
        return Response.ok().entity(response.build()).build();
    }

    /**
     * Import a new document from an EML file.
     *
     * @api {put} /document/eml Import a new document from an EML file
     * @apiName PutDocumentEml
     * @apiGroup Document
     * @apiParam {String} file File data
     * @apiError (client) ForbiddenError Access denied
     * @apiError (client) ValidationError Validation error
     * @apiError (server) StreamError Error reading the input file
     * @apiError (server) ErrorGuessMime Error guessing mime type
     * @apiError (client) QuotaReached Quota limit reached
     * @apiError (server) FileError Error adding a file
     * @apiPermission user
     * @apiVersion 1.5.0
     *
     * @param fileBodyPart File to import
     * @return Response
     */
    @PUT
    @Path("eml")
    @Consumes("multipart/form-data")
    @com.sismics.docs.rest.annotation.RequireAdminType({"ARCHIVE_ADMIN"})
    public Response importEml(@FormDataParam("file") FormDataBodyPart fileBodyPart) {
        if (!authenticate()) {
            throw new ForbiddenClientException();
        }

        // Validate input data
        ValidationUtil.validateRequired(fileBodyPart, "file");

        // Save the file to a temporary file
        java.nio.file.Path unencryptedFile;
        try {
            unencryptedFile = AppContext.getInstance().getFileService().createTemporaryFile();
            Files.copy(fileBodyPart.getValueAs(InputStream.class), unencryptedFile, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new ServerException("StreamError", "Error reading the input file", e);
        }

        // Read the EML file
        Properties props = new Properties();
        Session mailSession = Session.getDefaultInstance(props, null);
        EmailUtil.MailContent mailContent = new EmailUtil.MailContent();
        try (InputStream inputStream = Files.newInputStream(unencryptedFile)) {
            Message message = new MimeMessage(mailSession, inputStream);
            mailContent.setSubject(message.getSubject());
            mailContent.setDate(message.getSentDate());
            EmailUtil.parseMailContent(message, mailContent);
        } catch (IOException | MessagingException e) {
            throw new ServerException("StreamError", "Error reading the temporary file", e);
        }

        // Create the document
        Document document = new Document();
        document.setUserId(principal.getId());
        if (mailContent.getSubject() == null) {
            document.setTitle("Imported email from EML file");
        } else {
            document.setTitle(StringUtils.abbreviate(mailContent.getSubject(), 100));
        }
        document.setDescription(StringUtils.abbreviate(mailContent.getMessage(), 4000));
        document.setSubject(StringUtils.abbreviate(mailContent.getSubject(), 500));
        document.setFormat("EML");
        document.setSource("Email");
        document.setLanguage(ConfigUtil.getConfigStringValue(ConfigType.DEFAULT_LANGUAGE));
        if (mailContent.getDate() == null) {
            document.setCreateDate(new Date());
        } else {
            document.setCreateDate(mailContent.getDate());
        }

        // Save the document, create the base ACLs
        DocumentUtil.createDocument(document, principal.getId());

        // Raise a document created event
        DocumentCreatedAsyncEvent documentCreatedAsyncEvent = new DocumentCreatedAsyncEvent();
        documentCreatedAsyncEvent.setUserId(principal.getId());
        documentCreatedAsyncEvent.setDocumentId(document.getId());
        ThreadLocalContext.get().addAsyncEvent(documentCreatedAsyncEvent);

        // Add files to the document
        try {
            for (EmailUtil.FileContent fileContent : mailContent.getFileContentList()) {
                FileUtil.createFile(fileContent.getName(), null, fileContent.getFile(), fileContent.getSize(),
                        document.getLanguage(), principal.getId(), document.getId());
            }
        } catch (IOException e) {
            throw new ClientException(e.getMessage(), e.getMessage(), e);
        } catch (Exception e) {
            throw new ServerException("FileError", "Error adding a file", e);
        }

        JsonObjectBuilder response = Json.createObjectBuilder()
                .add("id", document.getId());
        return Response.ok().entity(response.build()).build();
    }

    /**
     * Deletes a document.
     *
     * @api {delete} /document/:id Delete a document
     * @apiName DeleteDocument
     * @apiGroup Document
     * @apiParam {String} id ID
     * @apiSuccess {String} status Status OK
     * @apiError (client) ForbiddenError Access denied
     * @apiError (client) NotFound Document not found
     * @apiPermission user
     * @apiVersion 1.5.0
     *
     * @param id Document ID
     * @return Response
     */
    @DELETE
    @Path("{id: [a-z0-9\\-]+}")
    public Response delete(
            @PathParam("id") String id) {
        if (!authenticate()) {
            throw new ForbiddenClientException();
        }

        // Get the document
        DocumentDao documentDao = new DocumentDao();
        FileDao fileDao = new FileDao();
        AclDao aclDao = new AclDao();
        if (!aclDao.checkPermission(id, PermType.WRITE, getTargetIdList(null))) {
            throw new NotFoundException();
        }
        Document document = documentDao.getById(id);
        if (document == null) {
            throw new NotFoundException();
        }
        checkDocumentWritableLock(document);
        List<File> fileList = fileDao.getByDocumentId(principal.getId(), id);

        // Delete the document
        documentDao.delete(id, principal.getId());

        for (File file : fileList) {
            // Raise file deleted event
            FileDeletedAsyncEvent fileDeletedAsyncEvent = new FileDeletedAsyncEvent();
            fileDeletedAsyncEvent.setUserId(principal.getId());
            fileDeletedAsyncEvent.setFileId(file.getId());
            fileDeletedAsyncEvent.setFileSize(file.getSize());
            ThreadLocalContext.get().addAsyncEvent(fileDeletedAsyncEvent);
        }

        // Raise a document deleted event
        DocumentDeletedAsyncEvent documentDeletedAsyncEvent = new DocumentDeletedAsyncEvent();
        documentDeletedAsyncEvent.setUserId(principal.getId());
        documentDeletedAsyncEvent.setDocumentId(id);
        ThreadLocalContext.get().addAsyncEvent(documentDeletedAsyncEvent);

        // Always return OK
        JsonObjectBuilder response = Json.createObjectBuilder()
                .add("status", "ok");
        return Response.ok().entity(response.build()).build();
    }

    /**
     * Checkout a document.
     *
     * @api {post} /document/:id/checkout Checkout a document
     * @apiName PostDocumentCheckout
     * @apiGroup Document
     * @apiParam {String} id Document ID
     * @apiSuccess {String} status Status
     * @apiSuccess {String} message Message
     * @apiError (client) ForbiddenError Access denied
     * @apiError (client) NotFound Document not found
     * @apiError (client) AlreadyCheckedOut Document is already checked out
     * @apiPermission user
     * @apiVersion 1.13.0
     *
     * @param id Document ID
     * @return Response
     */
    @POST
    @Path("{id: [a-z0-9\\-]+}/checkout")
    public Response checkout(@PathParam("id") String id) {
        if (!authenticate()) {
            throw new ForbiddenClientException();
        }

        AclDao aclDao = new AclDao();
        if (!aclDao.checkPermission(id, PermType.WRITE, getTargetIdList(null))) {
            throw new ForbiddenClientException();
        }

        DocumentDao documentDao = new DocumentDao();
        Document document = documentDao.getById(id);
        if (document == null) {
            throw new NotFoundException();
        }
        checkDocumentWritableLock(document);

        boolean success = documentDao.checkout(id, principal.getId());
        if (!success) {
            throw new ClientException("AlreadyCheckedOut", "Document is already checked out");
        }

        JsonObjectBuilder response = Json.createObjectBuilder()
                .add("status", "ok")
                .add("message", "Document checked out successfully");
        return Response.ok().entity(response.build()).build();
    }

    /**
     * Checkin a document.
     *
     * @api {post} /document/:id/checkin Checkin a document
     * @apiName PostDocumentCheckin
     * @apiGroup Document
     * @apiParam {String} id Document ID
     * @apiSuccess {String} status Status
     * @apiSuccess {String} message Message
     * @apiError (client) ForbiddenError Access denied
     * @apiError (client) NotFound Document not found
     * @apiError (client) NotCheckedOutByUser Document is not checked out by current user
     * @apiPermission user
     * @apiVersion 1.13.0
     *
     * @param id Document ID
     * @return Response
     */
    @POST
    @Path("{id: [a-z0-9\\-]+}/checkin")
    public Response checkin(@PathParam("id") String id) {
        if (!authenticate()) {
            throw new ForbiddenClientException();
        }

        AclDao aclDao = new AclDao();
        if (!aclDao.checkPermission(id, PermType.WRITE, getTargetIdList(null))) {
            throw new ForbiddenClientException();
        }

        DocumentDao documentDao = new DocumentDao();
        Document document = documentDao.getById(id);
        if (document == null) {
            throw new NotFoundException();
        }

        boolean success = documentDao.checkin(id, principal.getId());
        if (!success) {
            throw new ClientException("NotCheckedOutByUser", "Document is not checked out by current user");
        }

        JsonObjectBuilder response = Json.createObjectBuilder()
                .add("status", "ok")
                .add("message", "Document checked in successfully");
        return Response.ok().entity(response.build()).build();
    }

    /**
     * Archive a document.
     *
     * @api {post} /document/:id/archive Archive a document
     * @apiName PostDocumentArchive
     * @apiGroup Document
     * @apiParam {String} id Document ID
     * @apiSuccess {String} status Status
     * @apiSuccess {String} message Message
     * @apiError (client) ForbiddenError Access denied
     * @apiError (client) NotFound Document not found
     * @apiError (client) AlreadyArchived Document is already archived
     * @apiPermission user
     * @apiVersion 1.13.0
     *
     * @param id Document ID
     * @return Response
     */
    /**
     * Restore a document from archive.
     *
     * @api {post} /document/:id/restore Restore a document from archive
     * @apiName PostDocumentRestore
     * @apiGroup Document
     * @apiParam {String} id Document ID
     * @apiSuccess {String} status Status
     * @apiSuccess {String} message Message
     * @apiError (client) ForbiddenError Access denied
     * @apiError (client) NotFound Document not found
     * @apiError (client) NotArchived Document is not archived
     * @apiPermission user
     * @apiVersion 1.13.0
     *
     * @param id Document ID
     * @return Response
     */
    @POST
    @Path("{id: [a-z0-9\\-]+}/restore")
    @com.sismics.docs.rest.annotation.RequireAdminType({"ARCHIVE_ADMIN"})
    public Response restore(@PathParam("id") String id) {
        if (!authenticate()) {
            throw new ForbiddenClientException();
        }

        AclDao aclDao = new AclDao();
        if (!aclDao.checkPermission(id, PermType.WRITE, getTargetIdList(null))) {
            throw new ForbiddenClientException();
        }

        DocumentDao documentDao = new DocumentDao();
        Document document = documentDao.getById(id);
        if (document == null) {
            throw new NotFoundException();
        }

        if (!"已归档".equals(document.getStatus())) {
            throw new ClientException("NotArchived", "Document is not archived");
        }

        document.setStatus("已批准");
        documentDao.update(document, principal.getId());

        JsonObjectBuilder response = Json.createObjectBuilder()
                .add("status", "ok")
                .add("message", "Document restored successfully");
        return Response.ok().entity(response.build()).build();
    }

    /**
     * Destroy a document (permanent delete).
     *
     * @api {post} /document/:id/destroy Destroy a document
     * @apiName PostDocumentDestroy
     * @apiGroup Document
     * @apiParam {String} id Document ID
     * @apiSuccess {String} status Status
     * @apiSuccess {String} message Message
     * @apiError (client) ForbiddenError Access denied
     * @apiError (client) NotFound Document not found
     * @apiError (client) NotArchived Document must be archived first
     * @apiPermission user
     * @apiVersion 1.13.0
     *
     * @param id Document ID
     * @return Response
     */
    @POST
    @Path("{id: [a-z0-9\\-]+}/destroy")
    @com.sismics.docs.rest.annotation.RequireAdminType({"ARCHIVE_ADMIN"})
    public Response destroy(@PathParam("id") String id) {
        if (!authenticate()) {
            throw new ForbiddenClientException();
        }

        AclDao aclDao = new AclDao();
        if (!aclDao.checkPermission(id, PermType.WRITE, getTargetIdList(null))) {
            throw new ForbiddenClientException();
        }

        DocumentDao documentDao = new DocumentDao();
        Document document = documentDao.getById(id);
        if (document == null) {
            throw new NotFoundException();
        }

        if (!"已归档".equals(document.getStatus())) {
            throw new ClientException("NotArchived", "Document must be archived before destruction");
        }

        documentDao.delete(id, principal.getId());

        JsonObjectBuilder response = Json.createObjectBuilder()
                .add("status", "ok")
                .add("message", "Document destroyed successfully");
        return Response.ok().entity(response.build()).build();
    }

    /**
     * Update tags list on a document.
     *
     * @param documentId Document ID
     * @param tagList Tag ID list
     */
    private void updateTagList(String documentId, List<String> tagList) {
        if (tagList != null) {
            TagDao tagDao = new TagDao();
            Set<String> tagSet = new HashSet<>();
            Set<String> tagIdSet = new HashSet<>();
            List<TagDto> tagDtoList = tagDao.findByCriteria(new TagCriteria().setTargetIdList(getTargetIdList(null)), null);
            for (TagDto tagDto : tagDtoList) {
                tagIdSet.add(tagDto.getId());
            }
            for (String tagId : tagList) {
                if (!tagIdSet.contains(tagId)) {
                    throw new ClientException("TagNotFound", MessageFormat.format("Tag not found: {0}", tagId));
                }
                tagSet.add(tagId);
            }
            tagDao.updateTagList(documentId, tagSet);
        }
    }

    /**
     * Update relations list on a document.
     *
     * @param documentId Document ID
     * @param relationList Relation ID list
     */
    private void updateRelationList(String documentId, List<String> relationList) {
        if (relationList != null) {
            DocumentDao documentDao = new DocumentDao();
            RelationDao relationDao = new RelationDao();
            Set<String> documentIdSet = new HashSet<>();
            for (String targetDocId : relationList) {
                // ACL are not checked, because the editing user is not forced to view the target document
                Document document = documentDao.getById(targetDocId);
                if (document != null && !documentId.equals(targetDocId)) {
                    documentIdSet.add(targetDocId);
                }
            }
            relationDao.updateRelationList(documentId, documentIdSet);
        }
    }

    private JsonObjectBuilder createDocumentObjectBuilder(DocumentDto documentDto) {
        return Json.createObjectBuilder()
                .add("create_date", documentDto.getCreateTimestamp())
                .add("description", JsonUtil.nullable(documentDto.getDescription()))
                .add("file_id", JsonUtil.nullable(documentDto.getFileId()))
                .add("id", documentDto.getId())
                .add("language", documentDto.getLanguage())
                .add("shared", documentDto.getShared())
                .add("title", documentDto.getTitle())
                .add("update_date", documentDto.getUpdateTimestamp());
    }

    private static JsonArrayBuilder createTagsArrayBuilder(List<TagDto> tagDtoList) {
        JsonArrayBuilder tags = Json.createArrayBuilder();
        for (TagDto tagDto : tagDtoList) {
            tags.add(Json.createObjectBuilder()
                    .add("id", tagDto.getId())
                    .add("name", tagDto.getName())
                    .add("color", tagDto.getColor()));
        }
        return tags;
    }
}
