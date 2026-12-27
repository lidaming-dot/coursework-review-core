// 本次新增。提供页面选段调用的最小接口，捕获提示、提交参数和跳转。
import { homeworkPage } from "./original-homework.mjs";
import { diaryPage } from "./original-diary.mjs";

const ref = value => ({ value });
const computed = read => ({ get value() { return read(); } });

class ClassroomDate extends Date {
    constructor(...args) {
        if (args.length === 0) super("2032-05-10T12:00:00");
        else super(...args);
    }
}

function base() {
    const trace = { toasts: [], loading: false, destinations: [], delays: [] };
    return {
        ref, computed, trace, Date: ClassroomDate,
        uni: {
            showToast(event) { trace.toasts.push(event.title); },
            showLoading() { trace.loading = true; },
            hideLoading() { trace.loading = false; },
            redirectTo(event) { trace.destinations.push(event.url); },
        },
        setTimeout(task, delay) { trace.delays.push(delay); task(); },
    };
}

export function homework(options = {}) {
    const ports = base();
    const posts = [];
    const RequestAnswerResForm = {
        endDate: options.due ?? "2032-05-11T18:00:00",
        isRead: options.graded ? 1 : 0,
    };
    Object.assign(ports, {
        RequestAnswerResForm,
        answerForm: { content: options.text ?? "" },
        uploadedFiles: ref([]),
        uploadedImageFiles: ref([]),
        // 只运行页面初始化的 immediate 回调，不模拟后续 Vue 渲染。
        watch(read, observer, config) { if (config.immediate) observer(read()); },
        upload(item) { return !(options.reject ?? []).includes(item.url ?? item.localUrl); },
        async apiSubmitHomeWork(form) {
            posts.push({ ...form });
            return { code: options.status ?? 0 };
        },
    });
    return { page: homeworkPage(ports), ports, posts };
}

export function journal(options = {}) {
    const ports = base();
    const posts = [];
    Object.assign(ports, {
        DiaryForm: { state: options.graded ? 1 : 0, content: options.text ?? "" },
        selectedDate: ref(options.date ?? "2032-05-10T08:00:00"),
        isLoading: ref(false),
        diaryDates: ref([]),
        InsertDiaryForm: {},
        refreshes: 0,
        async apiDairyLog(form) {
            posts.push({ ...form });
            if (options.fail) throw new Error("本地回调中断");
            return options.reply ?? { code: 0 };
        },
        async handleGetDateLog() { ports.refreshes++; },
    });
    return { page: diaryPage(ports), ports, posts };
}

export function selection() {
    return {
        type: "choose",
        data: [
            { fileType: "image", name: "sketch.png", tempFilePath: "sample-image" },
            { fileType: "file", name: "demo_notes.txt", tempFilePath: "sample-note" },
        ],
    };
}
