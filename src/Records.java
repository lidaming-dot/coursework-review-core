// 本次新增。只提供原方法读写到的数据字段，所有样例由 Example 在内存中构造。
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;

final class CommonResult<T> {
    private int code;
    private T data;
    private String message;
    int getCode() { return code; }
    T getData() { return data; }
    String getMsg() { return message; }
    void setCode(int code) { this.code = code; }
    void setData(T data) { this.data = data; }
    void setMsg(String message) { this.message = message; }
}

// 保留原方法用到的 getter 名，便于对照服务层调用。
record apiGetHomeWorkDetailDTO(Integer getHomeworkId, Integer getStudentId) {}
record ApiIsSubmitHomeWorkDTO(Long getHomeWorkId, Long getStudentId) {}
record HomeworkDetailVo(Integer getHomeworkId, Integer getId, Integer getScore,
                        String getComment, Timestamp getReadDate) {}
record ApiLogDTO(Long getUserId, Long getProjectId, String getContent) {}
record LogDato(Integer getId, String getAdvice, Integer getScore) {}
record User(int getId) {}
record ReviewSession(User current) {}
record MultipartFile(String name, String getContentType, byte[] content) {}

final class ApiGetHomeWorkVO {
    int id;
    String title;
    LocalDateTime endDate;
    boolean submitted;
    void setTitle(String value) { title = value; }
    void setEndDate(LocalDateTime value) { endDate = value; }
    void setId(int value) { id = value; }
    void setSubmitted(boolean value) { submitted = value; }
}

class DetailView {
    List<String> images = List.of(), attachments = List.of();
    void setImageUrls(List<String> value) { images = value; }
    void setFileNames(List<String> value) { attachments = value; }
}

final class ApiGetHomeWorkDetailVO extends DetailView {
    String content, comment;
    Integer read, score;
    Timestamp readAt;
    LocalDateTime endDate;
    void setEndDate(LocalDateTime value) { endDate = value; }
    void setContent(String value) { content = value; }
    void setComment(String value) { comment = value; }
    void setScore(Integer value) { score = value; }
    void setReadDate(Timestamp value) { readAt = value; }
    void setIsRead(Integer value) { read = value; }
}

final class ApiGetDateLogVO extends DetailView {
    Integer id, state, score;
    String content, advice;
    Long reviewer;
    LocalDateTime logDate;
    void copyFrom(Log source) {
        id = source.id;
        state = source.state;
        score = source.score;
        content = source.content;
        advice = source.advice;
        reviewer = source.teacher;
        logDate = source.logDate;
    }
}

abstract class Row implements Cloneable {
    Integer id;
    Integer getId() { return id; }
    Object column(String name) {
        if ("id".equals(name)) return id;
        throw new IllegalArgumentException("内存表不识别字段 " + name);
    }
    // 这里只浅复制字段。样例不会原地改写时间对象，更新时总是替换为新值。
    Row copy() {
        try { return (Row) super.clone(); }
        catch (CloneNotSupportedException impossible) { throw new AssertionError(impossible); }
    }
}

final class Student extends Row {
    private final int reviewer;
    Student(int id, int reviewer) { this.id = id; this.reviewer = reviewer; }
    int getExpertId() { return reviewer; }
}

final class Homework extends Row {
    private final int projectId, classId;
    private final String title;
    private final LocalDateTime end;
    private int submissions, reviews;

    Homework(int id, int projectId, int classId, String title, LocalDateTime end) {
        this.id = id;
        this.projectId = projectId;
        this.classId = classId;
        this.title = title;
        this.end = end;
    }
    @Override Object column(String key) {
        return switch (key) {
            case "project_id" -> projectId;
            case "class_id" -> classId;
            default -> super.column(key);
        };
    }
    String getTitle() { return title; }
    LocalDateTime getEndDate() { return end; }
    int getSubmitNum() { return submissions; }
    void setSubmitNum(int n) { submissions = n; }
    int getOverNum() { return reviews; }
    void setOverNum(int n) { reviews = n; }
}

abstract class AttachmentRow extends Row {
    String urlImg, urlFile, content;
    Integer score;
    String getUrlImg() { return urlImg; }
    void setUrlImg(String value) { urlImg = value; }
    String getUrlFile() { return urlFile; }
    void setUrlFile(String value) { urlFile = value; }
    String getContent() { return content; }
    void setContent(String value) { content = value; }
    Integer getScore() { return score; }
    void setScore(Integer value) { score = value; }
}

final class HomeworkDetail extends AttachmentRow {
    Integer assignment, student, reviewer, read;
    String comment;
    Timestamp submitAt, readAt;

    @Override Object column(String key) {
        return switch (key) {
            case "homework_id" -> assignment;
            case "student_id" -> student;
            default -> super.column(key);
        };
    }

    // 仅演练从页面提交正文或附件时的非空字段合并。
    void applySubmission(HomeworkDetail patch) {
        if (patch.content != null) content = patch.content;
        if (patch.urlImg != null) urlImg = patch.urlImg;
        if (patch.urlFile != null) urlFile = patch.urlFile;
        reviewer = patch.reviewer;
        read = patch.read;
        submitAt = patch.submitAt;
    }
    void setHomeworkId(int value) { assignment = value; }
    void setStudentId(int value) { student = value; }
    void setExpertId(int value) { reviewer = value; }
    void setSubmitDate(Timestamp value) { submitAt = value; }
    void setIsRead(int value) { read = value; }
    Integer getIsRead() { return read; }
    String getComment() { return comment; }
    void setComment(String value) { comment = value; }
    Timestamp getReadDate() { return readAt; }
    void setReadDate(Timestamp value) { readAt = value; }
}

final class Log extends AttachmentRow {
    Long user, project, teacher;
    LocalDateTime logDate, submitted, confirmed;
    Integer state;
    String advice;
    @Override Object column(String key) {
        return switch (key) {
            case "user_id" -> user;
            case "project_id" -> project;
            case "log_date" -> logDate;
            default -> super.column(key);
        };
    }
    void setUserId(long value) { user = value; }
    void setProjectId(long value) { project = value; }
    void setTeacherId(long value) { teacher = value; }
    void setLogDate(LocalDateTime value) { logDate = value; }
    void setSubmitDate(LocalDateTime value) { submitted = value; }
    void setConfirmDate(LocalDateTime value) { confirmed = value; }
    void setState(int value) { state = value; }
    void setAdvice(String value) { advice = value; }
}
