# 国培 · 作业提交与学习日志

学员只传了一张图片，没填正文。移动端点击提交时会提示“先填写作答正文”，老师那边的提交人数却可能已经加了一。这个仓库从两端各保留一组原方法，用同样的合成情景解释两个判断为什么会分开。

我在项目中负责作业和学习日志的前后端，以及移动端实现。这里选取一期 Java 服务里的十个方法，以及两个移动页面的脚本片段。原平台依赖的 Web 容器、数据库、文件服务和移动运行环境由本地适配器隔离。两侧可独立运行，不需要安装第三方包或启动网络服务。

## 一分钟复现

**服务端**使用 JDK 17 或更新版本。在仓库根目录运行以下命令，编译产物进入 `out`。

```console
javac "@sources.txt"
java -cp out Example
java -cp out Checks
```

**移动端**使用 Node.js 18.17 或更新版本。只需 Node 自带的模块。

```console
node mobile/example.mjs
node --test mobile/checks.mjs
```

本次在 JDK 21、Node.js 24 上复验，14 项 Java 测试和 9 项页面测试通过。两个入口运行各自的原方法。页面端使用本地回调，未向 Java 发起 HTTP 请求。

## 看一次提交

Java 演练用一名学员和一份合成作业，先传图片，再补正文，最后评阅两次。以下是 `Example` 的实际输出节选。

```text
打开作业  正文=空  提交人数=0  批阅计数=0  列表标记=未交
上传附件  正文=空  提交人数=1  批阅计数=0  列表标记=已交
提交正文  正文=窗边的树  提交人数=1  批阅计数=0  列表标记=已交
首次评阅  正文=窗边的树  提交人数=1  批阅计数=1  列表标记=已交
修改评语  正文=窗边的树  提交人数=1  批阅计数=1  列表标记=已交
```

再看移动端。页面回调把图片和普通文件放进不同列表，上传结束后统计结果。点击提交还要单独检查正文。

```text
已选图片 1 普通文件 1
正文为空时 先填写作答正文 · 正文提交次数 0
补写正文后 已提交作答 · 正文提交次数 1
```

两边判断的依据可以从 [OriginalCoursework.java](src/OriginalCoursework.java) 和 [original-homework.mjs](mobile/original-homework.mjs) 里找到。

```mermaid
flowchart TD
    A[选择附件] --> B[附件交接成功]
    B --> C{本人已有作答明细吗}
    D[点击提交] --> E{正文为空吗}
    E -->|是| F[页面提示补写正文]
    E -->|否| C
    C -->|否| G[创建明细并增加提交人数]
    C -->|是| H[更新明细]
    G --> I[列表按明细是否存在显示已交]
    H --> I
    I --> J[首次评阅增加已批阅计数]
```

- `UploadHomeWorkFiles` 和 `apiSubmitHomeWorkNoFiles` 都按作业、学员查询明细。首次建立明细会增加提交人数，顺序追加正文不会再增加。
- `apiGetHomeWork` 按项目和班级取题，再逐题查询学员的作答明细。测试给同一班增加第二道题，能看到两次个人明细查询。这里统计的是本地方法调用。
- `homeworkDetailSave` 用已阅标记区别首次评阅与修订，修改评语时不会再次累计。

## 再看日志的日期

[OriginalJournal.java](src/OriginalJournal.java) 中，`apiGetDateLog` 用学员、项目和当日的时间区间读取。写入时 `ApilogInsert` 先按学员和项目查旧记录。在同一份内存表上用两个日期运行，第二天写入会更新上一行的日期，导致前一天的查询不再命中。

还有一处分支值得单独看。查不到旧记录时，`ApilogInsert` 填充了新变量 `Insertlog`，实际传给插入方法的是查询结果 `log`。演练中的内存表拒绝空对象，原方法捕获异常并返回失败。先走日志附件入口会创建一行，再交正文时会进入已有记录的更新分支。

```text
空表先写日志  返回码=-1  收到空对象次数=1
先传附件再写日志  当天可读=true
次日再写  前一天可读=false  日志行数=1
```

[original-diary.mjs](mobile/original-diary.mjs) 在提交前检查已评阅状态、所选日期和空白正文。保存成功后，页面更新日历标记并回读。测试还会让回调失败，确认加载状态能复位。

## 代码来源与范围

| 文件 | 原实现和本次整理的分界 |
| --- | --- |
| [OriginalCoursework.java](src/OriginalCoursework.java) | 原作业列表、正文提交、答案详情、提交判断、附件、批阅六个方法。移除服务注解、调试输出及环境配置，提示和附件链接通用化 |
| [OriginalJournal.java](src/OriginalJournal.java) | 原日志正文、附件、批阅和按日查询四个方法。会话、属性复制、文件和时钟接入本地端口，保留原变量和分支 |
| [original-homework.mjs](mobile/original-homework.mjs) 和 [original-diary.mjs](mobile/original-diary.mjs) | 从两个页面提取监听、分流、提交及日期判断。新增外层函数和上传结果计数回调，替换页面标识与提示语 |
| [Ports.java](src/Ports.java)、[Records.java](src/Records.java) | 本次新增。使用内存记录和筛选条件提供原方法需要的少量调用。图片和附件只用合成字节和相对标识，路径对象只做字符串分解，不读写实际文件 |
| [fixtures.mjs](mobile/fixtures.mjs)、[Java 示例](src/Example.java)、[Java 检查](src/Checks.java)、[页面示例](mobile/example.mjs)、[页面检查](mobile/checks.mjs) | 本次新增的合成数据、固定日期、事件记录及回归用例 |

内存表按编号读取副本，对提交正文或附件时的非空内容字段做合并。页面只执行初始监听，上传与延迟回调在本地同步完成。演练可以核对控制流和计数变化，无法代替原数据库的并发、事务测试或移动设备上的真实交互。这里复现的边界不能直接推断为线上事故。

如果重新设计，我会先让教学方明确附件是否允许独立交卷，再决定正式提交的标记。日志读写应共用同一个学习日期。当前选段保留原有判断，便于比较两种规则会影响哪些入口。
