package com.dksys.biz.user.gm.gm02.mapper;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface GM02Mapper {

	Map<String, String> selectLoginUserAuthProfile(Map<String, String> paramMap);

	int selectTargetDeptCodeCount(Map<String, String> paramMap);

	List<Map<String, Object>> selectTargetDeptList(Map<String, String> paramMap);

	Map<String, Object> selectLatestGuide(Map<String, String> paramMap);

	List<Map<String, Object>> selectDeptMatrixList(Map<String, String> paramMap);

	int selectPlanDocCount(Map<String, String> paramMap);

	List<Map<String, Object>> selectPlanDocList(Map<String, String> paramMap);

	Map<String, Object> selectPlanDocDetail(Map<String, String> paramMap);

	List<Map<String, Object>> selectDeptIndivPlanList(Map<String, String> paramMap);

	List<Map<String, Object>> selectPlanFileList(Map<String, String> paramMap);

	Map<String, String> selectPlanFileInfo(Map<String, String> paramMap);

	List<Map<String, Object>> selectBundleZipFiles(Map<String, Object> paramMap);

	String selectNextPlanDocNo(Map<String, String> paramMap);

	int selectNextRevNo(Map<String, String> paramMap);

	int insertPlanDoc(Map<String, String> paramMap);

	int updatePlanDoc(Map<String, String> paramMap);

	int deletePlanDoc(Map<String, String> paramMap);

	List<Map<String, Object>> selectAllDeptHierarchy(Map<String, String> paramMap);

	List<Map<String, Object>> selectManageTargetDeptList(Map<String, String> paramMap);

	int ensureTargetDeptRootCode(Map<String, String> paramMap);

	int deactivateTargetDeptCodes(Map<String, String> paramMap);

	int mergeTargetDeptCode(Map<String, String> paramMap);
}
