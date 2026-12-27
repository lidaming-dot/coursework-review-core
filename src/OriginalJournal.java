// 原学习日志写入、附件、批阅和按日期读取方法。
import java.io.IOException;
import java.nio.file.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

final class OriginalJournal extends Ports {
    OriginalJournal(Workspace db, Clock clock) {
        super(db, clock);
    }

    public CommonResult<Boolean> ApilogInsert(ApiLogDTO apiLogDTO) {
        CommonResult<Boolean> result = new CommonResult<>();
        try{
            Long userId = apiLogDTO.getUserId();
            Long projectId = apiLogDTO.getProjectId();
            QueryWrapper<Log> wrapper = new QueryWrapper<>();
            wrapper.eq("user_id", userId).eq("project_id", projectId);
            Log log = mapper.selectOne(wrapper);
            int insert = 0;
            if(log != null){
                String diaryContent = apiLogDTO.getContent();
                log.setUserId(userId);
                log.setProjectId(projectId);
                log.setContent(diaryContent);
                log.setLogDate(LocalDateTime.now(clock));
                log.setSubmitDate(LocalDateTime.now(clock));
                log.setState(0);
                insert = mapper.updateById(log);
            }else{
                Log Insertlog = new Log();
                String diaryContent = apiLogDTO.getContent();
                Insertlog.setUserId(userId);
                Insertlog.setProjectId(projectId);
                Insertlog.setContent(diaryContent);
                Insertlog.setLogDate(LocalDateTime.now(clock));
                Insertlog.setSubmitDate(LocalDateTime.now(clock));
                Insertlog.setState(0);
                insert = mapper.insert(log);
            }
            if(insert > 0){
                result.setCode(0);
                result.setMsg("日志写入完成");
                result.setData(true);
            }
            else {
                result.setCode(-1);
                result.setMsg("日志写入失败");
                result.setData(false);
            }
        }catch (Exception e){
            result.setCode(-1);
            result.setMsg("日志写入异常"+e.getMessage());
            result.setData(false);
        }
        return result;
    }

    public CommonResult<String> UploadDiaryFiles(MultipartFile file, Long projectId, Long userId,String date) throws IOException {
        CommonResult<String> Fileresult = files.uploadDiaryFiles(file, userId, projectId,date);
        if(Fileresult.getCode() != 200){
            return Fileresult;
        }
        String deskPath = Fileresult.getData();
        Path path = Paths.get(deskPath);
        String fileName = path.getFileName().toString();
        String filePath = path.getParent().toString();
        String loadPathOrFileName;
        CommonResult<String> result = new CommonResult<>();
        QueryWrapper<Log> wrapper = new QueryWrapper<>();
        wrapper.eq("user_id",userId).eq("project_id",projectId);
        Log log = mapper.selectOne(wrapper);
        int insert = 0;
        if(log == null){
            Log insertLog = new Log();
            insertLog.setUserId(userId);
            insertLog.setProjectId(projectId);
            insertLog.setLogDate(LocalDateTime.now(clock));
            insertLog.setSubmitDate(LocalDateTime.now(clock));
            insertLog.setState(0);
            if (Objects.requireNonNull(file.getContentType()).startsWith("image/")) {
                insertLog.setUrlImg(filePath);
                loadPathOrFileName = files.preview(filePath, fileName);
            }else{
                insertLog.setUrlFile(filePath);
                loadPathOrFileName = fileName.substring(fileName.indexOf('_') + 1);
            }
            insert = mapper.insert(insertLog);
        }else{
            log.setUserId(userId);
            log.setProjectId(projectId);
            log.setLogDate(LocalDateTime.now(clock));
            log.setSubmitDate(LocalDateTime.now(clock));
            log.setState(0);
            if (Objects.requireNonNull(file.getContentType()).startsWith("image/")) {
                log.setUrlImg(filePath);
                loadPathOrFileName = files.preview(filePath, fileName);
            }else{
                log.setUrlFile(filePath);
                loadPathOrFileName = fileName.substring(fileName.indexOf('_') + 1);
            }
            insert = mapper.update(log,wrapper);
        }
        if(insert > 0){
            result.setCode(200);
            result.setMsg("附件处理完成");
            result.setData(loadPathOrFileName);
        }
        else {
            result.setCode(500);
            result.setMsg("附件处理失败");
            return result;
        }
        return result;
    }

    public CommonResult<Void> logsave(LogDato log, ReviewSession session) {
        User user = session.current();
        try {
            QueryWrapper<Log> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("id", log.getId());
            Log selectOne = mapper.selectOne(queryWrapper);
            Boolean result=false;
            CommonResult<Void> commonResult=new CommonResult<>();
            if (selectOne != null) {
                selectOne.setTeacherId(Long.valueOf(user.getId()));
                selectOne.setConfirmDate(LocalDateTime.now(clock));
                selectOne.setState(1);
                selectOne.setAdvice(log.getAdvice());
                selectOne.setScore(log.getScore());
                result = updateById(selectOne);
            }
            if (result) {
                commonResult.setCode(200);
                commonResult.setMsg("评阅完成");
            }
            else {
                commonResult.setCode(400);
                commonResult.setMsg("评阅失败");
            }
            return commonResult;
        }catch (Exception e){
            CommonResult<Void> commonResult = new CommonResult<>();
            commonResult.setCode(500);
            commonResult.setMsg("评阅异常"+e.getMessage());
            return commonResult;
        }
    }

    public CommonResult<ApiGetDateLogVO> apiGetDateLog(Long userId, Long projectId, String date) {
        CommonResult<ApiGetDateLogVO> result = new CommonResult<>();
        ApiGetDateLogVO apiGetDateLogVO = new ApiGetDateLogVO();
        try {
            LocalDate localDate = LocalDate.parse(date, DateTimeFormatter.ofPattern("yyyy-MM-dd"));
            LocalDateTime startOfDay = localDate.atStartOfDay();
            LocalDateTime endOfDay = localDate.atTime(LocalTime.MAX);
            QueryWrapper<Log> wrapper = new QueryWrapper<>();
            wrapper.eq("user_id", userId)
                    .eq("project_id", projectId)
                    .between("log_date", startOfDay, endOfDay);
            Log log = logMapper.selectOne(wrapper);
            if(log != null){
                apiGetDateLogVO.copyFrom(log);
                apiGetDateLogVO.setFileNames(getFileNames(log.getUrlFile(), userId, projectId,date));
                apiGetDateLogVO.setImageUrls(getImageFileNames(userId,projectId,log.getUrlImg(),date));
                result.setCode(0);
                result.setData(apiGetDateLogVO);
                result.setMsg("日志读取完成");
            }else{
                result.setCode(-1);
                result.setData(null);
            }
        }catch (Exception e){
            result.setCode(-1);
            result.setMsg("日志查询异常" + e.getMessage());
            result.setData(null);
        }
        return result;
    }
}
