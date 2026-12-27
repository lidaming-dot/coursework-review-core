// 学习日志页面脚本节选。函数外壳和依赖参数为本次新增。
export function diaryPage(ports) {
	const { computed, Date, uni, DiaryForm, selectedDate, isLoading, diaryDates,
			InsertDiaryForm, apiDairyLog, handleGetDateLog } = ports;

	const isSubmitDisabled = computed(() => {
		return DiaryForm.state === 1;
	});
	const submitButtonText = computed(() => {
		if (isLoading.value) return "提交中";
		if (DiaryForm.state === 1) return "已评阅";
		return "提交日志";
	});

	function getZeroTime(date) {
		const d = new Date(date);
		d.setHours(0, 0, 0, 0);
		return d.getTime();
	}
	const submitDiary = async () => {
		if (isSubmitDisabled.value) return;
		const now = getZeroTime(new Date());
		const endDate = getZeroTime(new Date(selectedDate.value));
		if (now != endDate) {
			uni.showToast({
				title: "只能填写当天日志",
				icon: 'none',
				duration: 1000,
			});
			return;
		}
		if (DiaryForm.content == null || DiaryForm.content.trim() == "") {
			uni.showToast({
				title: "请填写学习内容",
				icon: 'none',
				duration: 1000,
			});
			return;
		}
		try {
			isLoading.value = true;
			InsertDiaryForm.date = selectedDate.value;
			InsertDiaryForm.content = DiaryForm.content;
			const res = await apiDairyLog(InsertDiaryForm);
			if (res.code === 0) {
				uni.showToast({
					title: res.msg || "日志已提交",
					icon: 'success'
				});
				if (!diaryDates.value.includes(selectedDate.value)) {
					diaryDates.value.push(selectedDate.value);
				}
				await handleGetDateLog()
			} else {
				throw new Error(res.msg || "日志未保存");
			}
		} catch (error) {
			uni.showToast({
				title: error.message || "提交未完成",
				icon: 'none'
			});
		} finally {
			isLoading.value = false;
		}
	};

	return { isSubmitDisabled, submitButtonText, submitDiary };
}
