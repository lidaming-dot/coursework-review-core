// 新增的离线特征测试。只记录原方法在明确的内存表约定下表现出的结果。
import java.time.LocalDateTime;
import java.util.*;

public final class Checks {
    @FunctionalInterface interface Case { void run(Example sample) throws Exception; }
    static int passed;

    static void check(String name, Case test) throws Exception {
        test.run(new Example());
        passed++;
        System.out.println("通过  " + name);
    }

    static void equal(Object actual, Object expected) {
        if (!Objects.equals(actual, expected))
            throw new AssertionError("预期 " + expected + "，得到 " + actual);
    }

    public static void main(String[] args) throws Exception {
        check("题目按班级与项目筛选，明细按本人匹配", e -> {
            e.coursework.apiSubmitHomeWorkNoFiles(41, 7, "正文");
            var cards = e.coursework.apiGetHomeWork(9L, 3L, 7L).getData();
            equal(cards.size(), 1);
            equal(cards.get(0).id, 41);
            equal(cards.get(0).submitted, true);
            equal(e.coursework.apiGetHomeWork(9L, 3L, 8L).getData().get(0).submitted, false);
            equal(e.coursework.apiGetHomeWork(9L, 4L, 7L).getData().get(0).id, 42);
        });

        check("列表每道题查询一次本人明细", e -> {
            e.db.work.insert(new Homework(50, 9, 3, "第二道题", LocalDateTime.parse("2032-06-01T12:00")));
            int before = e.db.answers.singleReads;
            equal(e.coursework.apiGetHomeWork(9L, 3L, 7L).getData().size(), 2);
            equal(e.db.answers.singleReads - before, 2);
        });

        check("没有明细时未提交，详情返回空", e -> {
            equal(e.submitted(7), false);
            var result = e.coursework.apiGetHomeWorkDetail(new apiGetHomeWorkDetailDTO(41, 7));
            equal(result.getCode(), -1);
            equal(result.getData(), null);
        });

        check("只有附件也计入提交人数", e -> {
            var image = e.coursework.UploadHomeWorkFiles(Example.IMAGE, 7L, 41L);
            equal(image.getCode(), 200);
            equal(e.task().getSubmitNum(), 1);
            equal(e.answer(7).getContent(), null);
            equal(e.submitted(7), true);
            equal(e.answer(7).reviewer, 31);
            equal(e.submitted(8), false);
        });

        check("文件和图片分别回显，追加正文不重复计数", e -> {
            var image = e.coursework.UploadHomeWorkFiles(Example.IMAGE, 7L, 41L);
            var file = e.coursework.UploadHomeWorkFiles(Example.NOTE, 7L, 41L);
            equal(file.getData(), "demo_notes.txt");
            equal(e.coursework.apiSubmitHomeWorkNoFiles(41, 7, "晴天").getData(), true);
            var data = e.coursework.apiGetHomeWorkDetail(new apiGetHomeWorkDetailDTO(41, 7)).getData();
            equal(data.attachments, List.of("demo_notes.txt"));
            equal(data.images, List.of(image.getData()));
            equal(data.content, "晴天");
            equal(e.task().getSubmitNum(), 1);
        });

        check("两位学员独立作答，同一人重交只覆盖自己的正文", e -> {
            e.coursework.apiSubmitHomeWorkNoFiles(41, 7, "初稿");
            e.coursework.apiSubmitHomeWorkNoFiles(41, 8, "另一位");
            e.coursework.apiSubmitHomeWorkNoFiles(41, 7, "修订稿");
            equal(e.task().getSubmitNum(), 2);
            equal(e.answer(7).getContent(), "修订稿");
            equal(e.answer(8).getContent(), "另一位");
            equal(e.answer(8).reviewer, 32);
        });

        check("拒收附件不创建明细", e -> {
            e.db.files.refuseNext = true;
            equal(e.coursework.UploadHomeWorkFiles(Example.NOTE, 7L, 41L).getCode(), 503);
            equal(e.db.answers.size(), 0);
            equal(e.task().getSubmitNum(), 0);
        });

        check("首次批阅加一，修订评分不再累计", e -> {
            e.coursework.apiSubmitHomeWorkNoFiles(41, 7, "光线");
            equal(e.grade(82, "补充时间").getCode(), 0);
            equal(e.grade(90, "收到修改").getCode(), 0);
            equal(e.task().getOverNum(), 1);
            var detail = e.coursework.apiGetHomeWorkDetail(new apiGetHomeWorkDetailDTO(41, 7)).getData();
            equal(detail.read, 1);
            equal(detail.score, 90);
            equal(detail.comment, "收到修改");
        });

        check("不存在的评阅明细不改变计数", e -> {
            var grade = new HomeworkDetailVo(41, 999, 90, "评语", null);
            equal(e.coursework.homeworkDetailSave(grade).getCode(), -1);
            equal(e.task().getOverNum(), 0);
        });

        check("日志首次写入传空对象，原方法返回失败", e -> {
            var result = e.journal.ApilogInsert(new ApiLogDTO(7L, 9L, "第一天"));
            equal(result.getCode(), -1);
            equal(result.getData(), false);
            equal(e.db.journals.attemptsWithNull, 1);
            equal(e.db.journals.size(), 0);
        });

        check("先传日志附件可创建明细，用项目、学员和日期取回", e -> {
            var upload = e.journal.UploadDiaryFiles(Example.NOTE, 9L, 7L, Example.TODAY);
            equal(upload.getData(), "notes.txt");
            equal(e.journal.ApilogInsert(new ApiLogDTO(7L, 9L, "树叶")).getCode(), 0);
            var today = e.journal.apiGetDateLog(7L, 9L, Example.TODAY).getData();
            equal(today.content, "树叶");
            equal(today.attachments, List.of("demo_notes.txt"));
            equal(e.journal.apiGetDateLog(8L, 9L, Example.TODAY).getData(), null);
            equal(e.journal.apiGetDateLog(7L, 10L, Example.TODAY).getData(), null);
            equal(e.journal.apiGetDateLog(7L, 9L, Example.NEXT).getData(), null);
        });

        check("日志评语、审核人和分数可回读", e -> {
            var image = e.journal.UploadDiaryFiles(Example.IMAGE, 9L, 7L, Example.TODAY);
            var row = e.journal.apiGetDateLog(7L, 9L, Example.TODAY).getData();
            equal(row.images, List.of(image.getData()));
            var grade = new LogDato(row.id, "加上日期", 87);
            equal(e.journal.logsave(grade, Example.REVIEWER).getCode(), 200);
            var graded = e.journal.apiGetDateLog(7L, 9L, Example.TODAY).getData();
            equal(graded.advice, "加上日期");
            equal(graded.score, 87);
            equal(graded.reviewer, 31L);
            equal(graded.state, 1);
        });

        check("次日提交复用上一行，按前一日查询为空", e -> {
            e.journal.UploadDiaryFiles(Example.NOTE, 9L, 7L, Example.TODAY);
            e.journal.ApilogInsert(new ApiLogDTO(7L, 9L, "第一天"));
            var before = e.journal.apiGetDateLog(7L, 9L, Example.TODAY).getData();
            var tomorrow = new OriginalJournal(e.db, Example.at(Example.NEXT));
            equal(tomorrow.ApilogInsert(new ApiLogDTO(7L, 9L, "第二天")).getCode(), 0);
            equal(tomorrow.apiGetDateLog(7L, 9L, Example.TODAY).getData(), null);
            var after = tomorrow.apiGetDateLog(7L, 9L, Example.NEXT).getData();
            equal(e.db.journals.size(), 1);
            equal(after.id, before.id);
            equal(after.content, "第二天");
        });

        check("日期查询包含当天的首尾时刻", e -> {
            for (String suffix : List.of("00:00:00", "23:59:59.999999999")) {
                var row = new Log();
                long project = e.db.journals.size() + 20L;
                row.setUserId(7L);
                row.setProjectId(project);
                row.setLogDate(LocalDateTime.parse(Example.TODAY + "T" + suffix));
                e.db.journals.insert(row);
                var found = e.journal.apiGetDateLog(7L, project, Example.TODAY).getData();
                equal(found.logDate, row.logDate);
            }
        });
        System.out.println(passed + " 个 Java 用例通过");
    }
}
