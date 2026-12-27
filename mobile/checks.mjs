// 本次新增，使用 Node 内置测试工具。页面回调绑定到独立的本地端口。
import { test } from "node:test";
import assert from "node:assert/strict";
import { homework, journal, selection } from "./fixtures.mjs";

test("截止时间等于当前时间仍允许作答，超过截止时间则禁用", () => {
    const same = homework({ due: "2032-05-10T12:00:00" });
    const late = homework({ due: "2032-05-10T11:59:59" });
    assert.equal(same.page.isSubmitButtonDisabled.value, false);
    assert.equal(late.page.isSubmitButtonDisabled.value, true);
    assert.equal(homework({ graded: true }).page.isSubmitButtonDisabled.value, true);
});

test("图片和普通文件分开保存，成功后关闭等待提示", async () => {
    const { ports, page } = homework();
    await page.handleUploadCallback(selection());
    assert.equal(ports.uploadedImageFiles.value[0].url, "sample-image");
    assert.equal(ports.uploadedFiles.value[0].fileName, "demo_notes.txt");
    assert.deepEqual(ports.trace.toasts, ["全部上传完成"]);
    assert.equal(ports.trace.loading, false);
});

test("部分失败和全部失败显示不同提示", async () => {
    const partial = homework({ reject: ["sample-image"] });
    await partial.page.handleUploadCallback(selection());
    assert.deepEqual(partial.ports.trace.toasts, ["1 份成功，1 份失败"]);
    const failed = homework({ reject: ["sample-image", "sample-note"] });
    await failed.page.handleUploadCallback(selection());
    assert.deepEqual(failed.ports.trace.toasts, ["没有文件上传成功"]);
});

test("附件上传成功也不会绕过正文空白判断", async () => {
    const { ports, page, posts } = homework({ text: "  \n " });
    await page.handleUploadCallback(selection());
    await page.handleSubmit();
    assert.equal(posts.length, 0);
    assert.equal(ports.trace.toasts.at(-1), "先填写作答正文");
    assert.equal(ports.trace.destinations.length, 0);
});

test("提交成功后延迟回列表，失败时不跳转", async () => {
    const ok = homework({ text: "窗边的树" });
    await ok.page.handleSubmit();
    assert.deepEqual(ok.posts, [{ content: "窗边的树" }]);
    assert.deepEqual(ok.ports.trace.delays, [1000]);
    assert.deepEqual(ok.ports.trace.destinations, ["coursework-list"]);
    const fail = homework({ text: "草稿", status: -1 });
    await fail.page.handleSubmit();
    assert.equal(fail.ports.trace.destinations.length, 0);
});

test("已评阅的日志被按钮和提交函数共同拦住", async () => {
    const { page, posts } = journal({ graded: true, text: "补记" });
    assert.equal(page.submitButtonText.value, "已评阅");
    assert.equal(page.isSubmitDisabled.value, true);
    await page.submitDiary();
    assert.equal(posts.length, 0);
});

test("错日和空白内容分别提示", async () => {
    const { page, ports, posts } = journal({ date: "2032-05-09T23:59:59", text: "  " });
    await page.submitDiary();
    ports.selectedDate.value = "2032-05-10T00:00:00";
    await page.submitDiary();
    assert.deepEqual(ports.trace.toasts, ["只能填写当天日志", "请填写学习内容"]);
    assert.equal(posts.length, 0);
});

test("同日两次回读只留下一个日期标记", async () => {
    const { page, ports, posts } = journal({ text: "第一稿" });
    await page.submitDiary();
    ports.DiaryForm.content = "第二稿";
    await page.submitDiary();
    assert.deepEqual(posts.map(row => row.content), ["第一稿", "第二稿"]);
    assert.equal(ports.refreshes, 2);
    assert.deepEqual(ports.diaryDates.value, [ports.selectedDate.value]);
    assert.equal(ports.isLoading.value, false);
});

test("接口拒绝或抛错后，提交状态能复位", async () => {
    for (const options of [{ fail: true }, { reply: { code: -1, msg: "未完成" } }]) {
        const { ports, page } = journal({ ...options, text: "课堂" });
        await page.submitDiary();
        assert.equal(ports.isLoading.value, false);
        assert.equal(ports.refreshes, 0);
        assert.deepEqual(ports.diaryDates.value, []);
        assert.deepEqual(ports.trace.toasts, [options.fail ? "本地回调中断" : "未完成"]);
    }
});
