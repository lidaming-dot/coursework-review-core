// 新增的本机适配层。这里没有 ORM、Web 容器、外部数据库或真实文件服务。
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Predicate;

final class QueryWrapper<T extends Row> {
    private final List<Predicate<T>> conditions = new ArrayList<>();

    QueryWrapper<T> eq(String name, Object expected) {
        conditions.add(row -> {
            Object actual = row.column(name);
            if (actual instanceof Number a && expected instanceof Number b)
                return a.longValue() == b.longValue();
            return Objects.equals(actual, expected);
        });
        return this;
    }

    QueryWrapper<T> between(String name, LocalDateTime first, LocalDateTime last) {
        conditions.add(row -> row.column(name) instanceof LocalDateTime date
                && !date.isBefore(first) && !date.isAfter(last));
        return this;
    }

    boolean matches(T row) {
        return conditions.stream().allMatch(filter -> filter.test(row));
    }
}

final class Table<T extends Row> {
    private final Map<Integer,T> rows = new LinkedHashMap<>();
    private int nextId = 1;
    int singleReads, attemptsWithNull;

    @SuppressWarnings("unchecked")
    private T copy(T row) { return row == null ? null : (T) row.copy(); }

    int size() { return rows.size(); }

    T selectById(Number id) {
        return id == null ? null : copy(rows.get(id.intValue()));
    }

    List<T> selectList(QueryWrapper<T> query) {
        return rows.values().stream().filter(query::matches).map(this::copy).toList();
    }

    T selectOne(QueryWrapper<T> query) {
        singleReads++;
        List<T> hits = selectList(query);
        if (hits.size() > 1) throw new IllegalStateException("存在多条匹配记录");
        return hits.isEmpty() ? null : hits.get(0);
    }

    int insert(T row) {
        if (row == null) {
            attemptsWithNull++;
            throw new IllegalArgumentException("内存表收到空对象");
        }
        if (row.id == null) row.id = nextId;
        if (rows.containsKey(row.id)) throw new IllegalStateException("编号已使用");
        nextId = Math.max(nextId, row.id + 1);
        rows.put(row.id, copy(row));
        return 1;
    }

    int updateById(T row) {
        if (!rows.containsKey(row.id)) return 0;
        rows.put(row.id, copy(row));
        return 1;
    }

    int update(T patch, QueryWrapper<T> filter) {
        List<T> hits = selectList(filter);
        for (T old : hits) {
            if (old instanceof HomeworkDetail detail && patch instanceof HomeworkDetail incoming) {
                detail.applySubmission(incoming);
                updateById(old);
            } else if (old instanceof Log && Objects.equals(old.id, patch.id)) {
                updateById(patch);
            } else {
                throw new UnsupportedOperationException("不在本演练的更新范围内");
            }
        }
        return hits.size();
    }
}

final class MemoryFiles {
    private final Map<String,Map<String,byte[]>> folders = new LinkedHashMap<>();
    boolean refuseNext;

    CommonResult<String> uploadHomeWorkFiles(MultipartFile file, Long person, Long work) {
        return store(file, "answer-" + work + "-" + person);
    }

    CommonResult<String> uploadDiaryFiles(MultipartFile file, Long person, Long project, String date) {
        return store(file, "journal-" + project + "-" + person + "-" + date);
    }

    private CommonResult<String> store(MultipartFile file, String key) {
        var response = new CommonResult<String>();
        if (refuseNext) {
            refuseNext = false;
            response.setCode(503);
            response.setMsg("演练中拒绝接收附件");
            return response;
        }
        if (!file.name().matches("[A-Za-z0-9_-]+[.][A-Za-z0-9]+"))
            throw new IllegalArgumentException("请使用单一的合成文件名");
        String folder = key + (file.getContentType().startsWith("image/") ? "-image" : "-file");
        folders.computeIfAbsent(folder, ignored -> new LinkedHashMap<>())
               .put(file.name(), file.content().clone());
        response.setCode(200);
        response.setData(Path.of(folder, file.name()).toString());
        return response;
    }

    String preview(String folder, String file) { return folder + "/" + file; }

    List<String> names(String folder, boolean images) {
        if (folder == null) return List.of();
        return folders.getOrDefault(folder, Map.of()).keySet().stream()
                .map(name -> images ? preview(folder, name) : name).toList();
    }
}

final class Workspace {
    final Table<Student> students = new Table<>();
    final Table<Homework> work = new Table<>();
    final Table<HomeworkDetail> answers = new Table<>();
    final Table<Log> journals = new Table<>();
    final MemoryFiles files = new MemoryFiles();
}

abstract class Ports {
    final Table<Homework> homeworkMapper;
    final Table<Student> studentMapper;
    final Table<HomeworkDetail> homeworkDetailMapper, homeWorkDetailMapper;
    final Table<Log> mapper, logMapper;
    final MemoryFiles files;
    final Clock clock;

    Ports(Workspace db, Clock clock) {
        homeworkMapper = db.work;
        studentMapper = db.students;
        homeworkDetailMapper = homeWorkDetailMapper = db.answers;
        mapper = logMapper = db.journals;
        files = db.files;
        this.clock = clock;
    }

    boolean updateById(Log log) { return mapper.updateById(log) == 1; }
    List<String> getImageFileNames(Integer person, Integer work, String folder) {
        return files.names(folder, true);
    }
    List<String> getFileNames(Integer person, Integer work, String folder) {
        return files.names(folder, false);
    }
    List<String> getImageFileNames(Long person, Long project, String folder, String date) {
        return files.names(folder, true);
    }
    List<String> getFileNames(String folder, Long person, Long project, String date) {
        return files.names(folder, false);
    }
}
