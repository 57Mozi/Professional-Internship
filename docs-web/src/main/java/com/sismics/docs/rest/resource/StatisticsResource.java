package com.sismics.docs.rest.resource;

import com.sismics.docs.core.dao.DocumentDao;
import com.sismics.docs.core.dao.FileDao;
import com.sismics.docs.core.dao.UserDao;
import com.sismics.docs.core.dao.criteria.UserCriteria;
import com.sismics.docs.core.dao.dto.UserDto;
import com.sismics.docs.core.model.jpa.Document;
import com.sismics.docs.core.model.jpa.File;
import com.sismics.docs.rest.annotation.RequireAdminType;
import com.sismics.rest.exception.ForbiddenClientException;
import com.sismics.util.context.ThreadLocalContext;
import jakarta.json.Json;
import jakarta.json.JsonArrayBuilder;
import jakarta.json.JsonObjectBuilder;
import jakarta.persistence.EntityManager;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.Response;

import java.util.*;
import java.util.stream.Collectors;

@Path("/statistics")
public class StatisticsResource extends BaseResource {

    @GET
    @Path("secrecy")
    @RequireAdminType({"ARCHIVE_ADMIN"})
    public Response getSecrecyStatistics() {
        if (!authenticate()) {
            throw new ForbiddenClientException();
        }

        DocumentDao documentDao = new DocumentDao();
        List<Document> documents = documentDao.findAll(0, Integer.MAX_VALUE);

        Map<String, Long> secrecyCount = documents.stream()
                .collect(Collectors.groupingBy(
                        doc -> doc.getSecrecyLevel() != null ? doc.getSecrecyLevel() : "未分类",
                        Collectors.counting()));

        long total = secrecyCount.values().stream().mapToLong(Long::longValue).sum();

        JsonArrayBuilder data = Json.createArrayBuilder();
        secrecyCount.forEach((level, count) -> {
            data.add(Json.createObjectBuilder()
                    .add("level", level)
                    .add("count", count)
                    .add("percentage", total > 0 ? (count * 100.0 / total) : 0));
        });

        JsonObjectBuilder response = Json.createObjectBuilder()
                .add("total", total)
                .add("statistics", data)
                .add("data", data);

        return Response.ok().entity(response.build()).build();
    }

    @GET
    @Path("classification")
    @RequireAdminType({"ARCHIVE_ADMIN"})
    public Response getClassificationStatistics() {
        if (!authenticate()) {
            throw new ForbiddenClientException();
        }

        EntityManager em = ThreadLocalContext.get().getEntityManager();
        @SuppressWarnings("unchecked")
        List<Object[]> rows = em.createNativeQuery("""
                select coalesce(dcl.DCL_CODE_C, doc.DOC_IDCLASSIFICATION_C, 'UNCLASSIFIED') as type_code,
                       coalesce(dcl.DCL_NAME_C, doc.DOC_IDCLASSIFICATION_C, '未分类') as type_name,
                       count(*) as count
                from T_DOCUMENT doc
                left join T_DOC_CLASSIFICATION dcl on dcl.DCL_ID_C = doc.DOC_IDCLASSIFICATION_C
                where doc.DOC_DELETEDATE_D is null
                group by coalesce(dcl.DCL_CODE_C, doc.DOC_IDCLASSIFICATION_C, 'UNCLASSIFIED'),
                         coalesce(dcl.DCL_NAME_C, doc.DOC_IDCLASSIFICATION_C, '未分类')
                order by count(*) desc
                """).getResultList();

        long total = rows.stream().mapToLong(row -> ((Number) row[2]).longValue()).sum();
        JsonArrayBuilder data = Json.createArrayBuilder();
        for (Object[] row : rows) {
            long count = ((Number) row[2]).longValue();
            data.add(Json.createObjectBuilder()
                    .add("type_code", String.valueOf(row[0]))
                    .add("type_name", String.valueOf(row[1]))
                    .add("count", count)
                    .add("percentage", total > 0 ? (count * 100.0 / total) : 0));
        }

        return Response.ok().entity(Json.createObjectBuilder()
                .add("total", total)
                .add("statistics", data)
                .build()).build();
    }

    @GET
    @Path("version")
    @RequireAdminType({"ARCHIVE_ADMIN"})
    public Response getVersionStatistics() {
        if (!authenticate()) {
            throw new ForbiddenClientException();
        }

        DocumentDao documentDao = new DocumentDao();
        List<Document> documents = documentDao.findAll(0, Integer.MAX_VALUE);

        List<Map<String, Object>> docVersionStats = new ArrayList<>();
        for (Document doc : documents) {
            FileDao fileDao = new FileDao();
            List<File> files = fileDao.getAllVersionsByDocumentId(doc.getId());

            int maxVersion = files.stream()
                    .mapToInt(File::getVersion)
                    .max()
                    .orElse(0);

            docVersionStats.add(Map.of(
                    "document_id", doc.getId(),
                    "title", doc.getTitle(),
                    "version_count", maxVersion + 1,
                    "latest_version", maxVersion
            ));
        }

        docVersionStats.sort((a, b) -> Integer.compare((Integer) b.get("version_count"), (Integer) a.get("version_count")));
        List<Map<String, Object>> top10 = docVersionStats.size() > 10 ? docVersionStats.subList(0, 10) : docVersionStats;

        JsonArrayBuilder top10Array = Json.createArrayBuilder();
        JsonArrayBuilder top10AliasArray = Json.createArrayBuilder();
        top10.forEach(item -> {
            top10Array.add(Json.createObjectBuilder()
                    .add("document_id", (String) item.get("document_id"))
                    .add("title", (String) item.get("title"))
                    .add("version_count", (Integer) item.get("version_count"))
                    .add("latest_version", (Integer) item.get("latest_version")));
            top10AliasArray.add(Json.createObjectBuilder()
                    .add("document_id", (String) item.get("document_id"))
                    .add("title", (String) item.get("title"))
                    .add("version_count", (Integer) item.get("version_count"))
                    .add("latest_version", (Integer) item.get("latest_version")));
        });

        int avgVersions = docVersionStats.isEmpty() ? 0 :
                (int) docVersionStats.stream().mapToInt(item -> (Integer) item.get("version_count")).average().orElse(0);

        long versionedCount = docVersionStats.stream()
                .filter(item -> (Integer) item.get("version_count") > 1)
                .count();

        JsonObjectBuilder response = Json.createObjectBuilder()
                .add("total_documents", documents.size())
                .add("versioned_documents", versionedCount)
                .add("average_versions", avgVersions)
                .add("statistics", top10Array)
                .add("top10_frequent", top10AliasArray);

        return Response.ok().entity(response.build()).build();
    }

    @GET
    @Path("usage")
    @RequireAdminType({"ARCHIVE_ADMIN"})
    public Response getUsageStatistics() {
        if (!authenticate()) {
            throw new ForbiddenClientException();
        }

        EntityManager em = ThreadLocalContext.get().getEntityManager();
        @SuppressWarnings("unchecked")
        List<Object[]> actionRows = em.createNativeQuery("""
                select DAC_TYPE_C, count(*)
                from T_DOCUMENT_ACCESS
                group by DAC_TYPE_C
                order by count(*) desc
                """).getResultList();

        @SuppressWarnings("unchecked")
        List<Object[]> userRows = em.createNativeQuery("""
                select coalesce(u.USE_USERNAME_C, a.DAC_IDUSER_C) as username,
                       sum(case when a.DAC_TYPE_C = 'READ' then 1 else 0 end) as read_count,
                       sum(case when a.DAC_TYPE_C = 'DOWNLOAD' then 1 else 0 end) as download_count,
                       sum(case when a.DAC_TYPE_C = 'VERSION_UPDATE' then 1 else 0 end) as version_count,
                       count(*) as total_count
                from T_DOCUMENT_ACCESS a
                left join T_USER u on u.USE_ID_C = a.DAC_IDUSER_C
                group by coalesce(u.USE_USERNAME_C, a.DAC_IDUSER_C)
                order by count(*) desc
                limit 10
                """).getResultList();

        JsonArrayBuilder actionStats = Json.createArrayBuilder();
        JsonArrayBuilder actionStatsAlias = Json.createArrayBuilder();
        long readCount = 0;
        long downloadCount = 0;
        long versionUpdateCount = 0;
        for (Object[] row : actionRows) {
            String type = String.valueOf(row[0]);
            long count = ((Number) row[1]).longValue();
            if ("READ".equals(type)) {
                readCount = count;
            } else if ("DOWNLOAD".equals(type)) {
                downloadCount = count;
            } else if ("VERSION_UPDATE".equals(type)) {
                versionUpdateCount = count;
            }
            JsonObjectBuilder action = Json.createObjectBuilder()
                    .add("type", type)
                    .add("count", count);
            actionStats.add(action);
            actionStatsAlias.add(Json.createObjectBuilder()
                    .add("type", type)
                    .add("count", count));
        }

        JsonArrayBuilder topUsers = Json.createArrayBuilder();
        for (Object[] row : userRows) {
            topUsers.add(Json.createObjectBuilder()
                    .add("username", String.valueOf(row[0]))
                    .add("read_count", ((Number) row[1]).longValue())
                    .add("download_count", ((Number) row[2]).longValue())
                    .add("version_count", ((Number) row[3]).longValue())
                    .add("total_count", ((Number) row[4]).longValue()));
        }

        JsonObjectBuilder response = Json.createObjectBuilder()
                .add("read_count", readCount)
                .add("download_count", downloadCount)
                .add("version_update_count", versionUpdateCount)
                .add("statistics", actionStats)
                .add("actions", actionStatsAlias)
                .add("top_users", topUsers);

        return Response.ok().entity(response.build()).build();
    }

    @GET
    @Path("overview")
    @RequireAdminType({"ARCHIVE_ADMIN"})
    public Response getOverview() {
        if (!authenticate()) {
            throw new ForbiddenClientException();
        }

        DocumentDao documentDao = new DocumentDao();
        UserDao userDao = new UserDao();

        long docCount = documentDao.getDocumentCount();
        long userCount = userDao.getActiveUserCount();
        EntityManager em = ThreadLocalContext.get().getEntityManager();
        Number readCount = (Number) em.createNativeQuery("select count(*) from T_DOCUMENT_ACCESS where DAC_TYPE_C = 'READ'").getSingleResult();
        Number downloadCount = (Number) em.createNativeQuery("select count(*) from T_DOCUMENT_ACCESS where DAC_TYPE_C = 'DOWNLOAD'").getSingleResult();
        Number versionUpdateCount = (Number) em.createNativeQuery("select count(*) from T_DOCUMENT_ACCESS where DAC_TYPE_C = 'VERSION_UPDATE'").getSingleResult();
        Number versionedDocCount = (Number) em.createNativeQuery("select count(distinct FIL_IDDOC_C) from T_FILE where FIL_VERSION_N > 0 and FIL_DELETEDATE_D is null").getSingleResult();

        JsonObjectBuilder response = Json.createObjectBuilder()
                .add("document_count", docCount)
                .add("user_count", userCount)
                .add("read_count", readCount.longValue())
                .add("download_count", downloadCount.longValue())
                .add("version_update_count", versionUpdateCount.longValue())
                .add("versioned_document_count", versionedDocCount.longValue());

        return Response.ok().entity(response.build()).build();
    }
}
