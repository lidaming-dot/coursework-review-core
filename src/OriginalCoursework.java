// 原作业和评阅服务的六个方法。依赖由本次新增的 Ports 提供。
import java.nio.file.*;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.*;

final class OriginalCoursework extends Ports {
    OriginalCoursework(Workspace db, Clock clock) {
        super(db, clock);
    }

    public CommonResult<List<ApiGetHomeWorkVO>> apiGetHomeWork(Long projectId, Long classId, Long studentId) {
        CommonResult<List<ApiGetHomeWorkVO>> result = new CommonResult<>();
        ArrayList<ApiGetHomeWorkVO> apiGetHomeWorkVOS = new ArrayList<>();
        try{
            QueryWrapper<Homework> wrapper = new QueryWrapper<>();
            wrapper.eq("project_id", projectId)
                    .eq("class_id", classId);
            List<Homework> homeworkList = homeworkMapper.selectList(wrapper);
            for(Homework homework : homeworkList){
                ApiGetHomeWorkVO apiGetHomeWorkVO = new ApiGetHomeWorkVO();
                apiGetHomeWorkVO.setTitle(homework.getTitle());
                apiGetHomeWorkVO.setEndDate(homework.getEndDate());
                apiGetHomeWorkVO.setId(homework.getId());
                try {
                    Integer homeWorkId = homework.getId();
                    QueryWrapper<HomeworkDetail> HomeworkDetailWrapper = new QueryWrapper<>();
                    HomeworkDetailWrapper.eq("homework_id", homeWorkId).eq("student_id", studentId);
                    HomeworkDetail homeworkDetail = homeworkDetailMapper.selectOne(HomeworkDetailWrapper);
                    apiGetHomeWorkVO.setSubmitted(!(homeworkDetail == null));
                } catch (Exception e) {
                    apiGetHomeWorkVO.setSubmitted(false);
                }
                apiGetHomeWorkVOS.add(apiGetHomeWorkVO);
            }
            result.setCode(0);
            result.setMsg("查询完成");
            result.setData(apiGetHomeWorkVOS);
        }catch (Exception e){
            result.setCode(-1);
            result.setMsg("查询失败" + e.getMessage());
        }
        return result;
    }

    public CommonResult<Boolean> apiSubmitHomeWorkNoFiles(Integer homeworkId, Integer studentId, String content) {
        CommonResult<Boolean> result = new CommonResult<>();
        try {
            HomeworkDetail homeWorkDetail = new HomeworkDetail();
            homeWorkDetail.setHomeworkId(homeworkId);
            homeWorkDetail.setStudentId(studentId);
            homeWorkDetail.setContent(content);
            Timestamp timestamp = new Timestamp(clock.millis());
            homeWorkDetail.setSubmitDate(timestamp);
            homeWorkDetail.setIsRead(0);
            List<Student> studentList = studentMapper.selectList(new QueryWrapper<Student>().eq("id", studentId));
            Integer expertId = studentList.get(0).getExpertId();
            homeWorkDetail.setExpertId(expertId);
            Homework homework = homeworkMapper.selectById(homeworkId);
            HomeworkDetail homeworkDe= homeWorkDetailMapper.selectOne(new QueryWrapper<HomeworkDetail>().eq("homework_id", homeworkId).eq("student_id", studentId));
            int byId,i;
            if (homeworkDe == null) {
                 homework.setSubmitNum(homework.getSubmitNum() + 1);
                 byId = homeworkMapper.updateById(homework);
                 i = homeWorkDetailMapper.insert(homeWorkDetail);
            }
            else {
                homework.setSubmitNum(homework.getSubmitNum());
                byId = homeworkMapper.updateById(homework);
                i = homeWorkDetailMapper.update(homeWorkDetail, new QueryWrapper<HomeworkDetail>().eq("id",homeworkDe.getId()));
            }
            if(i > 0 && byId > 0){
                result.setCode(0);
                result.setMsg("作答成功");
                result.setData(true);
            }else{
                result.setCode(-1);
                result.setMsg("作答失败");
                result.setData(false);
            }
        }catch (Exception e){
            result.setCode(-1);
            result.setMsg("作答异常" + e.getMessage());
        }
        return result;
    }

    public CommonResult<ApiGetHomeWorkDetailVO> apiGetHomeWorkDetail(apiGetHomeWorkDetailDTO apiGetHomeWorkDetailDTO) {
        CommonResult<ApiGetHomeWorkDetailVO> result = new CommonResult<>();
        ApiGetHomeWorkDetailVO apiGetHomeWorkDetailVO = new ApiGetHomeWorkDetailVO();
        try{
            Integer homeworkId = apiGetHomeWorkDetailDTO.getHomeworkId();
            Integer studentId = apiGetHomeWorkDetailDTO.getStudentId();
            QueryWrapper<HomeworkDetail> wrapper = new QueryWrapper<>();
            wrapper.eq("homework_id", homeworkId)
                    .eq("student_id", studentId);
            HomeworkDetail homeWorkDetail = homeWorkDetailMapper.selectOne(wrapper);
            if(homeWorkDetail == null){
                result.setCode(-1);
                result.setMsg("未找到作答");
                result.setData(null);
            }else{
                Homework homework = homeworkMapper.selectById(homeworkId);
                apiGetHomeWorkDetailVO.setEndDate(homework.getEndDate());
                apiGetHomeWorkDetailVO.setComment(homeWorkDetail.getComment());
                apiGetHomeWorkDetailVO.setScore(homeWorkDetail.getScore());
                apiGetHomeWorkDetailVO.setReadDate(homeWorkDetail.getReadDate());
                apiGetHomeWorkDetailVO.setIsRead(homeWorkDetail.getIsRead());
                apiGetHomeWorkDetailVO.setContent(homeWorkDetail.getContent());
                apiGetHomeWorkDetailVO.setImageUrls(getImageFileNames(studentId, homeworkId ,homeWorkDetail.getUrlImg()));
                apiGetHomeWorkDetailVO.setFileNames(getFileNames(studentId, homeworkId, homeWorkDetail.getUrlFile()));
                result.setData(apiGetHomeWorkDetailVO);
                result.setCode(0);
                result.setMsg("已取回作答");
            }
        }catch (Exception e){
            result.setCode(-1);
            result.setMsg("读取失败" + e.getMessage());
        }
        return result;
    }

    public CommonResult<Boolean> apiIsSubmitHomeWork(ApiIsSubmitHomeWorkDTO apiIsSubmitHomeWorkDTO) {
        CommonResult<Boolean> result = new CommonResult<>();
        try {
            Long homeWorkId = apiIsSubmitHomeWorkDTO.getHomeWorkId();
            Long studentId = apiIsSubmitHomeWorkDTO.getStudentId();
            if (homeWorkId == null || studentId == null) {
                result.setCode(-1);
                result.setMsg("缺少编号");
            }
            QueryWrapper<HomeworkDetail> wrapper = new QueryWrapper<>();
            wrapper.eq("homework_id", homeWorkId).eq("student_id", studentId);
            HomeworkDetail homeworkDetail = homeworkDetailMapper.selectOne(wrapper);
            if (homeworkDetail == null) {
                result.setCode(0);
                result.setMsg("未提交");
                result.setData(false);
            } else {
                result.setData(true);
                result.setCode(0);
                result.setMsg("已提交");
            }
        } catch (Exception e) {
            result.setCode(-1);
            result.setMsg("查询异常" + e.getMessage());
        }
        return result;
    }

    public CommonResult<String> UploadHomeWorkFiles(MultipartFile file, Long studentId, Long homeWorkId) {
        CommonResult<String> Fileresult = files.uploadHomeWorkFiles(file, studentId, homeWorkId);
        if (Fileresult.getCode() != 200) {
            return Fileresult;
        }
        String deskPath = Fileresult.getData();
        Path path = Paths.get(deskPath);
        String fileName = path.getFileName().toString();
        String filePath = path.getParent().toString();
        String loadPathOrFileName ;
        CommonResult<String> result = new CommonResult<>();
        QueryWrapper<HomeworkDetail> wrapper = new QueryWrapper<>();
        wrapper.eq("homework_id", homeWorkId).eq("student_id", studentId);
        HomeworkDetail homeworkDetail = homeworkDetailMapper.selectOne(wrapper);
        HomeworkDetail homeWorkDetail = new HomeworkDetail();
        homeWorkDetail.setHomeworkId(homeWorkId.intValue());
        homeWorkDetail.setStudentId(studentId.intValue());
        Timestamp timestamp = new Timestamp(clock.millis());
        homeWorkDetail.setSubmitDate(timestamp);
        homeWorkDetail.setIsRead(0);
        Student student = studentMapper.selectById(studentId);
        Integer expertId = student.getExpertId();
        homeWorkDetail.setExpertId(expertId);
        if (Objects.requireNonNull(file.getContentType()).startsWith("image/")) {
            homeWorkDetail.setUrlImg(filePath);
            loadPathOrFileName = files.preview(filePath, fileName);
        } else {
            homeWorkDetail.setUrlFile(filePath);
            loadPathOrFileName = fileName;
        }
        Homework homework = homeworkMapper.selectById(homeWorkId);
        HomeworkDetail homeworkDe = homeworkDetailMapper.selectOne(new QueryWrapper<HomeworkDetail>().eq("homework_id", homeWorkId).eq("student_id", studentId));
        int byId, i;
        if (homeworkDe == null) {
            homework.setSubmitNum(homework.getSubmitNum() + 1);
            byId = homeworkMapper.updateById(homework);
            i = homeworkDetailMapper.insert(homeWorkDetail);
        } else {
            homework.setSubmitNum(homework.getSubmitNum());
            byId = homeworkMapper.updateById(homework);
            i = homeworkDetailMapper.update(homeWorkDetail, new QueryWrapper<HomeworkDetail>().eq("id", homeworkDe.getId()));
        }
        if (i > 0 && byId > 0) {
            result.setCode(200);
            result.setMsg("附件处理完成");
            result.setData(loadPathOrFileName);
        } else {
            result.setCode(500);
            result.setMsg("附件处理失败");
            return result;
        }
        return result;
    }

    public CommonResult<String> homeworkDetailSave(HomeworkDetailVo homeworkDetailVo) {
        CommonResult<String> rs = new CommonResult<>();
        try {
            Integer homeworkId = homeworkDetailVo.getHomeworkId();
            Homework homework = homeworkMapper.selectById(homeworkId);
            if (homework == null) {
                rs.setCode(-1);
                rs.setMsg("未找到作业");
                return rs;
            }
            Integer id = homeworkDetailVo.getId();
            HomeworkDetail homeworkDetail = homeworkDetailMapper.selectById(id);
            if (homeworkDetail == null) {
                rs.setCode(-1);
                rs.setMsg("未找到明细");
                return rs;
            }
            Integer score = homeworkDetailVo.getScore();
            String comment = homeworkDetailVo.getComment();
            if (homeworkDetail.getIsRead() == 0) {
                homework.setOverNum(homework.getOverNum() + 1);
                int homeworkUpdateCount = homeworkMapper.updateById(homework);
                if (homeworkUpdateCount > 0) {
                    rs.setCode(0);
                    rs.setMsg("计数已更新");
                } else {
                    rs.setCode(-1);
                    rs.setMsg("计数未更新");
                }
                homeworkDetail.setIsRead(1);
            }
            homeworkDetail.setScore(score);
            homeworkDetail.setComment(comment);
            homeworkDetail.setReadDate(homeworkDetailVo.getReadDate());
            int updateCount = homeworkDetailMapper.updateById(homeworkDetail);
            if (updateCount > 0) {
                rs.setCode(0);
                rs.setMsg("评阅完成");
            } else {
                rs.setCode(-1);
                rs.setMsg("评阅未保存");
            }
        } catch (Exception e) {
            rs.setCode(-1);
            rs.setMsg("评阅异常" + e.getMessage());
        }
        return rs;
    }
}
