package com.dksys.biz.user.gm.gm02.service;

import java.util.List;
import java.util.Map;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.springframework.web.multipart.MultipartHttpServletRequest;

public interface GM02Svc {

	Map<String, Object> selectUserAccessContext(Map<String, String> paramMap);

	List<Map<String, Object>> selectTargetDeptList(Map<String, String> paramMap);

	Map<String, Object> selectLatestGuide(Map<String, String> paramMap);

	List<Map<String, Object>> selectDeptMatrixList(Map<String, String> paramMap);

	int selectPlanDocCount(Map<String, String> paramMap);

	List<Map<String, Object>> selectPlanDocList(Map<String, String> paramMap);

	Map<String, Object> selectPlanDocDetail(Map<String, String> paramMap);

	List<Map<String, Object>> selectDeptIndivPlanList(Map<String, String> paramMap);

	Map<String, Object> savePlanDoc(Map<String, String> paramMap, MultipartHttpServletRequest mRequest);

	Map<String, Object> deletePlanDoc(Map<String, String> paramMap);

	void downloadPlanFile(String fileKey, String fallbackUserId, HttpServletRequest request, HttpServletResponse response) throws Exception;

	void downloadPlanBundleZip(Map<String, Object> paramMap, HttpServletRequest request, HttpServletResponse response) throws Exception;

	Map<String, Object> selectTargetDeptManageData(Map<String, String> paramMap);

	Map<String, Object> saveTargetDeptList(Map<String, Object> paramMap);
}
