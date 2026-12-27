// 本次新增的本地事件序列，没有浏览器或网络调用。
import { homework, journal, selection } from "./fixtures.mjs";

const answer = homework();
await answer.page.handleUploadCallback(selection());
await answer.page.handleSubmit();
console.log("已选图片", answer.ports.uploadedImageFiles.value.length,
            "普通文件", answer.ports.uploadedFiles.value.length);
console.log("正文为空时", answer.ports.trace.toasts.at(-1), "· 正文提交次数", answer.posts.length);
answer.ports.answerForm.content = "窗边的树";
await answer.page.handleSubmit();
console.log("补写正文后", answer.ports.trace.toasts.at(-1), "· 正文提交次数", answer.posts.length);

const diary = journal({ date: "2032-05-09T12:00:00", text: "观察记录" });
await diary.page.submitDiary();
console.log("昨天的日期", diary.ports.trace.toasts.at(-1));
diary.ports.selectedDate.value = "2032-05-10T09:00:00";
await diary.page.submitDiary();
console.log("今天的日期", diary.ports.trace.toasts.at(-1), "· 回读次数", diary.ports.refreshes);
