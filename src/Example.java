// 新增入口。所有班级、日期、内容、编号和附件字节都在本机临时构造。
import java.sql.Timestamp;
import java.time.*;

public final class Example {
    static final String TODAY = "2032-05-10", NEXT = "2032-05-11";
    static final int TASK = 41, LEARNER = 7;
    static final long COURSE = 9L, GROUP = 3L;
    static final MultipartFile IMAGE =
            new MultipartFile("sketch.png", "image/png", new byte[] {1, 2, 3});
    static final MultipartFile NOTE =
            new MultipartFile("demo_notes.txt", "text/plain", new byte[] {65, 66});
    static final ReviewSession REVIEWER = new ReviewSession(new User(31));

    final Workspace db = new Workspace();
    final OriginalCoursework coursework = new OriginalCoursework(db, at(TODAY));
    final OriginalJournal journal = new OriginalJournal(db, at(TODAY));

    Example() {
        db.students.insert(new Student(LEARNER, 31));
        db.students.insert(new Student(8, 32));
        var due = LocalDate.parse(NEXT).atTime(18, 0);
        db.work.insert(new Homework(TASK, 9, 3, "写一段课堂观察", due));
        db.work.insert(new Homework(42, 9, 4, "其他班的练习", due));
        db.work.insert(new Homework(43, 10, 3, "另一期的练习", due));
    }

    static Clock at(String date) {
        return Clock.fixed(Instant.parse(date + "T12:00:00Z"), ZoneOffset.UTC);
    }

    Homework task() { return db.work.selectById(TASK); }

    HomeworkDetail answer(int learner) {
        return db.answers.selectOne(new QueryWrapper<HomeworkDetail>()
                .eq("homework_id", TASK).eq("student_id", learner));
    }

    boolean submitted(int learner) {
        return coursework.apiIsSubmitHomeWork(
                new ApiIsSubmitHomeWorkDTO((long) TASK, (long) learner)).getData();
    }

    CommonResult<String> grade(int score, String comment) {
        var patch = new HomeworkDetailVo(TASK, answer(LEARNER).getId(), score, comment,
                Timestamp.from(at(TODAY).instant()));
        return coursework.homeworkDetailSave(patch);
    }

    void show(String step) {
        var row = answer(LEARNER);
        String text = row == null || row.getContent() == null ? "空" : row.getContent();
        System.out.printf("%s  正文=%s  提交人数=%d  批阅计数=%d  列表标记=%s%n",
                step, text, task().getSubmitNum(), task().getOverNum(),
                coursework.apiGetHomeWork(COURSE, GROUP, 7L)
                        .getData().get(0).submitted ? "已交" : "未交");
    }

    void demonstrate() throws Exception {
        show("打开作业");
        coursework.UploadHomeWorkFiles(IMAGE, 7L, 41L);
        show("上传附件");
        coursework.apiSubmitHomeWorkNoFiles(TASK, LEARNER, "窗边的树");
        show("提交正文");
        grade(82, "补上观察时间");
        show("首次评阅");
        grade(87, "已补充");
        show("修改评语");

        var first = journal.ApilogInsert(new ApiLogDTO(7L, COURSE, "首次记录"));
        System.out.printf("%n空表先写日志  返回码=%d  收到空对象次数=%d%n",
                first.getCode(), db.journals.attemptsWithNull);
        journal.UploadDiaryFiles(NOTE, COURSE, 7L, TODAY);
        journal.ApilogInsert(new ApiLogDTO(7L, COURSE, "今天的发现"));
        System.out.println("先传附件再写日志  当天可读="
                + (journal.apiGetDateLog(7L, COURSE, TODAY).getData() != null));
        var tomorrow = new OriginalJournal(db, at(NEXT));
        tomorrow.ApilogInsert(new ApiLogDTO(7L, COURSE, "新的观察"));
        System.out.printf("次日再写  前一天可读=%s  日志行数=%d%n",
                tomorrow.apiGetDateLog(7L, COURSE, TODAY).getData() != null, db.journals.size());
    }

    public static void main(String[] args) throws Exception {
        new Example().demonstrate();
    }
}
