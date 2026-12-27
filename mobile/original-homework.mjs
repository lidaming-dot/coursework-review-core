// 作业页面脚本节选。函数外壳、端口与上传回调计数器为本次新增。
export function homeworkPage(ports) {
	const { ref, watch, Date, uni, setTimeout, apiSubmitHomeWork, RequestAnswerResForm,
			answerForm, upload, uploadedFiles, uploadedImageFiles } = ports;
	let uploadnum = 0, successNum = 0, failNum = 0;
	const complete = item => {
		if (upload(item)) successNum++;
		else failNum++;
		uploadnum--;
		allUploaded();
	};
	const uploadImage = complete;
	const uploadFile = complete;

	const isSubmitButtonDisabled = ref(false);

	watch(() => RequestAnswerResForm.endDate, (newEndDate) => {
		if (newEndDate) {
			const currentDate = new Date();
			const endDateTime = new Date(newEndDate);
			if (currentDate > endDateTime) {
				isSubmitButtonDisabled.value = true;
			} else {
				isSubmitButtonDisabled.value = RequestAnswerResForm.isRead === 1;
			}
		}
	}, {
		immediate: true
	});

	const handleUploadCallback = async (e) => {
		uni.showLoading({
			title: "附件处理中"
		});
		successNum = 0;
		failNum = 0;
		if (e.type == 'success' || e.type == 'choose') {
			uploadnum = e.data.length;
			e.data.forEach(data => {
				if (data.fileType === "image") {
					const image = {
						url: data.tempFilePath,
						status: 'loadFromLocal'
					};
					uploadedImageFiles.value.push(image);
					uploadImage(image)
				} else {
					let file = {
						fileName: data.name,
						primevalName: '',
						localUrl: data.tempFilePath,
						status: 'loading'
					}
					uploadedFiles.value.push(file);
					uploadFile(file);
				}
			})
		} else if (e.type == 'warning') {
			uni.hideLoading();
			uni.showToast({
				title: "未选择文件",
				icon: 'error'
			});
		}
	};

	const allUploaded = () => {
		if (uploadnum === 0) {
			uni.hideLoading();
			if (successNum === 0) {
				uni.showToast({
					title: "没有文件上传成功",
					icon: 'error'
				});
			} else {
				if (failNum === 0) {
					uni.showToast({
						title: "全部上传完成",
						icon: 'success'
					});
				} else {
					uni.showToast({
						title: successNum + " 份成功，" + failNum + " 份失败",
						icon: 'none'
					});
				}
			}
		}
	}

	const handleSubmit = async () => {
		if (answerForm.content.trim() === "") {
			uni.showToast({
				title: "先填写作答正文",
				icon: "none",
				duration: 2000,
			});
			return;
		}
		let res = await apiSubmitHomeWork(answerForm);
		if (res.code === 0) {
			uni.showToast({
				title: "已提交作答",
				icon: "success",
				duration: 1000,
			});
			setTimeout(() => {
				uni.redirectTo({
					url: "coursework-list",
				});
			}, 1000);
		}
	};

	return { isSubmitButtonDisabled, handleUploadCallback, handleSubmit };
}
