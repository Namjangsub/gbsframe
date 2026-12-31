package com.dksys.biz.user.gm.gm02.service.impl;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletRequestWrapper;
import javax.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import com.dksys.biz.admin.cm.cm08.service.CM08Svc;
import com.dksys.biz.user.gm.gm02.mapper.GM02Mapper;
import com.dksys.biz.user.gm.gm02.service.GM02Svc;
import com.google.gson.Gson;

@Service
public class GM02SvcImpl implements GM02Svc {

	private static final Logger logger = LoggerFactory.getLogger(GM02SvcImpl.class);

	private static final String DEFAULT_CO_CD = "GUN";
	private static final String FILE_TRGT_TYP_DRAFT = "GM0201P01";
	private static final String FILE_TRGT_TYP_APPR = "GM0201P01_APPR";
	private static final String DEFAULT_COMON_CD = "FITR9905";

	private static final String DOC_TYPE_GUIDE = "GM02DOC01";
	private static final String DOC_TYPE_INDIV = "GM02DOC02";
	private static final String DOC_TYPE_DEPT = "GM02DOC03";
	private static final String DOC_TYPE_MONTHLY = "GM02DOC04";
	private static final String DOC_TYPE_HALF06 = "GM02DOC05";
	private static final String DOC_TYPE_REVISED = "GM02DOC06";

	private static final String STS_TEMP = "GM02STS01";
	private static final String STS_REG = "GM02STS02";
	private static final String STS_REQ = "GM02STS03";
	private static final String STS_APP = "GM02STS04";

	private static final Set<String> EXEC_USER_IDS = new HashSet<>(Arrays.asList("admin", "ceo", "emj8105", "kimjhv"));
	private static final List<String> EXEC_LEVEL_KEYWORDS = Arrays.asList("대표", "사장", "부사장", "전무", "상무", "이사", "임원");

	@Autowired
	private GM02Mapper gm02Mapper;

	@Autowired
	private CM08Svc cm08Svc;

	@Value("${file.uploadDir}")
	private String uploadDir;

	private static final class UserAccessProfile {
		String userId;
		String userNm;
		String coCd;
		String deptId;
		String viewDeptId;
		String deptPrefix5;
		String deptNm;
		boolean allView;
	}

	private String resolveAuthenticatedUserId(String fallbackUserId) {
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
			String name = auth.getName();
			if (name != null && !name.trim().isEmpty()) {
				return name.trim();
			}
		}
		return trimToEmpty(fallbackUserId);
	}

	private UserAccessProfile loadUserAccessProfile(String fallbackUserId) {
		String loginUserId = resolveAuthenticatedUserId(fallbackUserId);
		if (loginUserId.isEmpty()) {
			throw new IllegalStateException("로그인 사용자 정보를 확인할 수 없습니다. 다시 로그인해 주십시오.");
		}

		Map<String, String> q = new HashMap<>();
		q.put("userId", loginUserId);
		Map<String, String> row = gm02Mapper.selectLoginUserAuthProfile(q);

		UserAccessProfile profile = new UserAccessProfile();
		profile.userId = loginUserId;

		if (row == null || row.isEmpty()) {
			profile.userNm = loginUserId;
			profile.coCd = DEFAULT_CO_CD;
			profile.deptId = "";
			profile.viewDeptId = "";
			profile.deptPrefix5 = "";
			profile.deptNm = "";
			profile.allView = "admin".equalsIgnoreCase(loginUserId);
			return profile;
		}

		profile.userNm = trimToEmpty(row.get("userNm"));
		profile.coCd = defaultIfBlank(row.get("coCd"), DEFAULT_CO_CD);
		profile.deptId = trimToEmpty(row.get("deptId"));
		profile.viewDeptId = trimToEmpty(row.get("viewDeptId"));
		profile.deptPrefix5 = trimToEmpty(row.get("deptPrefix5"));
		profile.deptNm = trimToEmpty(row.get("deptNm"));

		String lowerId = loginUserId.toLowerCase(Locale.ROOT);
		String authInfo = trimToEmpty(row.get("authInfo")).toUpperCase(Locale.ROOT);
		String levelNm = trimToEmpty(row.get("levelNm"));
		String adminIds = trimToEmpty(row.get("gm02AdminIds"));

		boolean isExecOrAdmin = EXEC_USER_IDS.contains(lowerId)
				|| authInfo.contains("AUTH999")
				|| authInfo.contains("AUTH001");

		if (!isExecOrAdmin && !levelNm.isEmpty()) {
			for (String kw : EXEC_LEVEL_KEYWORDS) {
				if (levelNm.contains(kw)) {
					isExecOrAdmin = true;
					break;
				}
			}
		}

		if (!isExecOrAdmin && !adminIds.isEmpty()) {
			String[] tokens = adminIds.split(",");
			for (String token : tokens) {
				if (lowerId.equals(trimToEmpty(token).toLowerCase(Locale.ROOT))) {
					isExecOrAdmin = true;
					break;
				}
			}
		}

		profile.allView = isExecOrAdmin;
		return profile;
	}

	private void applyAccessFilter(Map<String, String> target, UserAccessProfile profile) {
		target.put("loginUserId", profile.userId);
		target.put("isAllView", profile.allView ? "Y" : "N");
		target.put("userDeptId", profile.deptId);
		target.put("userViewDeptId", profile.viewDeptId);
		target.put("userDeptPrefix5", profile.deptPrefix5);
		// coCd가 빈 값이면 전체(GUN+TRN) 조회를 유지한다.
		target.put("coCd", trimToEmpty(target.get("coCd")));
		int customCnt = gm02Mapper.selectTargetDeptCodeCount(target);
		target.put("useCustomDept", customCnt > 0 ? "Y" : "N");
	}

	private String deriveCoCdFromDeptId(String deptId, String fallbackCoCd) {
		String d = trimToEmpty(deptId).toUpperCase(Locale.ROOT);
		if (d.startsWith("TRN")) {
			return "TRN";
		}
		if (d.startsWith("GUN")) {
			return "GUN";
		}
		return defaultIfBlank(fallbackCoCd, DEFAULT_CO_CD);
	}

	private boolean isSameDepartment(UserAccessProfile profile, String targetDeptId) {
		String dept = trimToEmpty(targetDeptId);
		if (dept.isEmpty()) {
			return false;
		}
		if (!profile.deptId.isEmpty() && profile.deptId.equalsIgnoreCase(dept)) {
			return true;
		}
		if (!profile.viewDeptId.isEmpty() && profile.viewDeptId.equalsIgnoreCase(dept)) {
			return true;
		}
		if (!profile.deptPrefix5.isEmpty() && dept.length() >= 5
				&& profile.deptPrefix5.equalsIgnoreCase(dept.substring(0, 5))) {
			return true;
		}
		if (!profile.deptPrefix5.isEmpty() && profile.deptPrefix5.equalsIgnoreCase(dept)) {
			return true;
		}
		return false;
	}

	private boolean canViewDoc(UserAccessProfile profile, Map<String, ?> doc) {
		if (doc == null || doc.isEmpty()) {
			return false;
		}
		if (profile.allView) {
			return true;
		}
		String docTypeCd = strVal(doc.get("docTypeCd"));
		if (DOC_TYPE_GUIDE.equals(docTypeCd)) {
			return true;
		}
		String writerId = strVal(doc.get("writerId"));
		if (!writerId.isEmpty() && writerId.equalsIgnoreCase(profile.userId)) {
			return true;
		}
		return isSameDepartment(profile, strVal(doc.get("deptId")));
	}

	private boolean canModifyDoc(UserAccessProfile profile, Map<String, ?> doc) {
		if (doc == null || doc.isEmpty()) {
			return false;
		}
		String docTypeCd = strVal(doc.get("docTypeCd"));
		if (DOC_TYPE_GUIDE.equals(docTypeCd)) {
			return profile.allView;
		}
		if (profile.allView) {
			return true;
		}
		String writerId = strVal(doc.get("writerId"));
		if (!writerId.isEmpty() && writerId.equalsIgnoreCase(profile.userId)) {
			return true;
		}
		// 부서 취합/점검/수정 문서는 같은 소속부서 담당자도 보완 가능, 개인 사업계획은 본인 또는 관리자만 수정
		if (!DOC_TYPE_INDIV.equals(docTypeCd) && isSameDepartment(profile, strVal(doc.get("deptId")))) {
			return true;
		}
		return false;
	}

	@Override
	public Map<String, Object> selectUserAccessContext(Map<String, String> paramMap) {
		UserAccessProfile profile = loadUserAccessProfile(paramMap != null ? paramMap.get("userId") : null);
		Map<String, Object> res = new LinkedHashMap<>();
		res.put("userId", profile.userId);
		res.put("userNm", profile.userNm);
		res.put("coCd", profile.coCd);
		res.put("deptId", profile.deptId);
		res.put("viewDeptId", profile.viewDeptId);
		res.put("deptPrefix5", profile.deptPrefix5);
		res.put("deptNm", profile.deptNm);
		res.put("isAllView", profile.allView ? "Y" : "N");
		res.put("canManageGuide", profile.allView ? "Y" : "N");
		return res;
	}

	@Override
	public List<Map<String, Object>> selectTargetDeptList(Map<String, String> paramMap) {
		Map<String, String> query = new HashMap<>(paramMap != null ? paramMap : Collections.<String, String>emptyMap());
		UserAccessProfile profile = loadUserAccessProfile(query.get("userId"));
		applyAccessFilter(query, profile);
		return gm02Mapper.selectTargetDeptList(query);
	}

	@Override
	public Map<String, Object> selectLatestGuide(Map<String, String> paramMap) {
		Map<String, String> query = new HashMap<>(paramMap != null ? paramMap : Collections.<String, String>emptyMap());
		loadUserAccessProfile(query.get("userId"));
		query.put("coCd", trimToEmpty(query.get("coCd")));
		Map<String, Object> rawGuide = gm02Mapper.selectLatestGuide(query);
		if (rawGuide == null || rawGuide.isEmpty()) {
			return null;
		}
		// CamelMap.put()은 언더스코어 없는 키를 소문자로 변환하므로 LinkedHashMap으로 복사 후 camelCase 키 추가
		Map<String, Object> guide = new LinkedHashMap<>(rawGuide);
		Map<String, String> fParam = new HashMap<>();
		fParam.put("planDocNo", strVal(guide.get("planDocNo")));
		guide.put("fileList", gm02Mapper.selectPlanFileList(fParam));
		return guide;
	}

	@Override
	public List<Map<String, Object>> selectDeptMatrixList(Map<String, String> paramMap) {
		Map<String, String> query = new HashMap<>(paramMap != null ? paramMap : Collections.<String, String>emptyMap());
		UserAccessProfile profile = loadUserAccessProfile(query.get("userId"));
		applyAccessFilter(query, profile);
		return gm02Mapper.selectDeptMatrixList(query);
	}

	@Override
	public int selectPlanDocCount(Map<String, String> paramMap) {
		Map<String, String> query = new HashMap<>(paramMap != null ? paramMap : Collections.<String, String>emptyMap());
		UserAccessProfile profile = loadUserAccessProfile(query.get("userId"));
		applyAccessFilter(query, profile);
		return gm02Mapper.selectPlanDocCount(query);
	}

	@Override
	public List<Map<String, Object>> selectPlanDocList(Map<String, String> paramMap) {
		Map<String, String> query = new HashMap<>(paramMap != null ? paramMap : Collections.<String, String>emptyMap());
		UserAccessProfile profile = loadUserAccessProfile(query.get("userId"));
		applyAccessFilter(query, profile);
		return gm02Mapper.selectPlanDocList(query);
	}

	@Override
	public Map<String, Object> selectPlanDocDetail(Map<String, String> paramMap) {
		Map<String, String> query = new HashMap<>(paramMap != null ? paramMap : Collections.<String, String>emptyMap());
		UserAccessProfile profile = loadUserAccessProfile(query.get("userId"));
		String planDocNo = trimToEmpty(query.get("planDocNo"));
		if (planDocNo.isEmpty()) {
			throw new IllegalArgumentException("문서번호가 누락되었습니다.");
		}

		Map<String, Object> rawDetail = gm02Mapper.selectPlanDocDetail(query);
		if (rawDetail == null || rawDetail.isEmpty()) {
			throw new IllegalStateException("조회할 산출물 자료가 존재하지 않거나 삭제되었습니다.");
		}
		if (!canViewDoc(profile, rawDetail)) {
			throw new IllegalStateException("열람 권한이 없습니다. (소속부서 및 임원/관리자만 열람 가능합니다.)");
		}

		// CamelMap.put()은 언더스코어 없는 키를 소문자로 변환(fileList→filelist, canEdit→canedit)하므로 일반 맵으로 복사
		Map<String, Object> detail = new LinkedHashMap<>(rawDetail);
		Map<String, String> fileQuery = new HashMap<>();
		fileQuery.put("planDocNo", planDocNo);
		List<Map<String, Object>> fileList = gm02Mapper.selectPlanFileList(fileQuery);
		List<Map<String, Object>> draftFileList = new ArrayList<>();
		List<Map<String, Object>> apprFileList = new ArrayList<>();
		if (fileList != null) {
			for (Map<String, Object> f : fileList) {
				if ("APPR".equals(strVal(f.get("fileKind"))) || FILE_TRGT_TYP_APPR.equals(strVal(f.get("fileTrgtTyp")))) {
					apprFileList.add(f);
				} else {
					draftFileList.add(f);
				}
			}
		}
		detail.put("fileList", fileList != null ? fileList : Collections.emptyList());
		detail.put("draftFileList", draftFileList);
		detail.put("apprFileList", apprFileList);

		String docStsCd = strVal(detail.get("docStsCd"));
		boolean isLocked = STS_REQ.equals(docStsCd) || STS_APP.equals(docStsCd);
		detail.put("canEdit", (!isLocked && canModifyDoc(profile, detail)) ? "Y" : "N");
		detail.put("canDelete", (!isLocked && (profile.allView || profile.userId.equalsIgnoreCase(strVal(detail.get("writerId"))))) ? "Y" : "N");

		return detail;
	}

	@Override
	public List<Map<String, Object>> selectDeptIndivPlanList(Map<String, String> paramMap) {
		Map<String, String> query = new HashMap<>(paramMap != null ? paramMap : Collections.<String, String>emptyMap());
		UserAccessProfile profile = loadUserAccessProfile(query.get("userId"));
		String reqDeptId = trimToEmpty(query.get("deptId"));
		if (!profile.allView && !isSameDepartment(profile, reqDeptId)) {
			throw new IllegalStateException("타 부서의 개인 사업계획 자료는 조회할 수 없습니다.");
		}
		query.put("coCd", trimToEmpty(query.get("coCd")));
		return gm02Mapper.selectDeptIndivPlanList(query);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public Map<String, Object> savePlanDoc(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) {
		Map<String, String> saveMap = new HashMap<>(paramMap != null ? paramMap : Collections.<String, String>emptyMap());
		UserAccessProfile profile = loadUserAccessProfile(saveMap.get("userId"));

		String actionType = defaultIfBlank(saveMap.get("actionType"), "C").toUpperCase(Locale.ROOT);
		String planYy = trimToEmpty(saveMap.get("planYy"));
		String docTypeCd = trimToEmpty(saveMap.get("docTypeCd"));
		String planMm = trimToEmpty(saveMap.get("planMm"));
		String deptId = trimToEmpty(saveMap.get("deptId"));
		String coCd = deriveCoCdFromDeptId(deptId, defaultIfBlank(saveMap.get("coCd"), profile.coCd));
		String docTitle = trimToEmpty(saveMap.get("docTitle"));
		String docStsCd = defaultIfBlank(saveMap.get("docStsCd"), STS_REG);
		String apprUseYn = "Y".equalsIgnoreCase(saveMap.get("apprUseYn")) ? "Y" : "N";

		// Phase 1~2는 첨부자료 관리 방식(결재연계는 Phase 3)이므로 결재상태 직접 주입 방지
		if (!STS_TEMP.equals(docStsCd) && !STS_REG.equals(docStsCd)) {
			docStsCd = STS_REG;
		}
		if (planYy.length() != 4 || !planYy.matches("\\d{4}")) {
			throw new IllegalStateException("사업연도(YYYY)를 올바르게 입력해 주십시오.");
		}
		if (docTypeCd.isEmpty()) {
			throw new IllegalStateException("문서유형을 선택해 주십시오.");
		}
		if (DOC_TYPE_INDIV.equals(docTypeCd)) {
			throw new IllegalStateException("개인 사업계획 등록 기능은 사용하지 않습니다.");
		}
		if (docTitle.isEmpty()) {
			throw new IllegalStateException("문서 제목을 입력해 주십시오.");
		}

		// 문서유형별 기준월 정규화
		if (DOC_TYPE_GUIDE.equals(docTypeCd) || DOC_TYPE_INDIV.equals(docTypeCd) || DOC_TYPE_DEPT.equals(docTypeCd)) {
			planMm = "00";
		} else if (DOC_TYPE_HALF06.equals(docTypeCd)) {
			planMm = "06";
		} else if (DOC_TYPE_MONTHLY.equals(docTypeCd)) {
			if (!planMm.matches("0[1-9]|1[0-2]")) {
				throw new IllegalStateException("월간 점검보고는 기준월(01~12)을 선택해 주십시오.");
			}
		} else if (DOC_TYPE_REVISED.equals(docTypeCd)) {
			if (planMm.isEmpty()) {
				planMm = "00";
			} else if (!"00".equals(planMm) && !planMm.matches("0[1-9]|1[0-2]")) {
				throw new IllegalStateException("수정사업계획의 기준월 값이 올바르지 않습니다.");
			}
		}

		// 부서 기본값 보강 및 권한 검증
		if (deptId.isEmpty()) {
			deptId = !profile.deptPrefix5.isEmpty() ? profile.deptPrefix5 : profile.deptId;
		}
		if (deptId.isEmpty()) {
			throw new IllegalStateException("대상 부서를 선택해 주십시오.");
		}
		coCd = deriveCoCdFromDeptId(deptId, coCd);
		if (DOC_TYPE_GUIDE.equals(docTypeCd) && !profile.allView) {
			throw new IllegalStateException("작성지침 등록·수정은 임원 또는 사업계획 관리자만 가능합니다.");
		}
		if (!DOC_TYPE_GUIDE.equals(docTypeCd) && !profile.allView && !isSameDepartment(profile, deptId)) {
			throw new IllegalStateException("타 부서 자료는 등록·수정할 수 없습니다. 소속 부서를 선택해 주십시오.");
		}

		saveMap.put("coCd", coCd);
		saveMap.put("planYy", planYy);
		saveMap.put("planMm", planMm);
		saveMap.put("docTypeCd", docTypeCd);
		saveMap.put("deptId", deptId);
		saveMap.put("docTitle", docTitle);
		saveMap.put("docStsCd", docStsCd);
		saveMap.put("apprUseYn", apprUseYn);
		saveMap.put("userId", profile.userId);
		saveMap.put("pgmId", defaultIfBlank(saveMap.get("pgmId"), FILE_TRGT_TYP_DRAFT));

		String planDocNo = trimToEmpty(saveMap.get("planDocNo"));
		List<String> deleteKeys = parseDeleteFileKeys(saveMap.get("deleteFileArr"));

		if ("U".equals(actionType) && !planDocNo.isEmpty()) {
			// DB 변경 직전 실시간 Final Pre-Check
			Map<String, String> chkQ = new HashMap<>();
			chkQ.put("planDocNo", planDocNo);
			Map<String, Object> existing = gm02Mapper.selectPlanDocDetail(chkQ);
			if (existing == null || existing.isEmpty()) {
				throw new IllegalStateException("수정 대상 자료가 이미 삭제되었거나 존재하지 않습니다.");
			}
			String curSts = strVal(existing.get("docStsCd"));
			if (STS_REQ.equals(curSts) || STS_APP.equals(curSts)) {
				throw new IllegalStateException("이미 결재가 진행 중이거나 완료된 자료는 수정할 수 없습니다.");
			}
			if (!canModifyDoc(profile, existing)) {
				throw new IllegalStateException("해당 자료를 수정할 권한이 없습니다.");
			}

			// 파일 삭제 대상이 실제 이 문서 소속인지 검증 후 삭제
			deleteOwnedFiles(planDocNo, deleteKeys);

			int updated = gm02Mapper.updatePlanDoc(saveMap);
			if (updated <= 0) {
				throw new IllegalStateException("자료 수정에 실패했습니다. 화면을 새로고침 후 다시 시도해 주십시오.");
			}
		} else {
			// 신규 등록 채번
			planDocNo = gm02Mapper.selectNextPlanDocNo(saveMap);
			int revNo = 1;
			if (DOC_TYPE_REVISED.equals(docTypeCd) || DOC_TYPE_GUIDE.equals(docTypeCd)) {
				revNo = gm02Mapper.selectNextRevNo(saveMap);
			}
			saveMap.put("planDocNo", planDocNo);
			saveMap.put("fileTrgtKey", planDocNo);
			saveMap.put("revNo", String.valueOf(revNo));
			saveMap.put("writerId", profile.userId);

			int inserted = gm02Mapper.insertPlanDoc(saveMap);
			if (inserted <= 0) {
				throw new IllegalStateException("자료 등록에 실패했습니다.");
			}
		}

		// 첨부파일 업로드: 부서점검본(GM0201P01)과 결재완료본(GM0201P01_APPR)을 구분 저장 (단일 트랜잭션, 공용 CM08Svc 무수정 호출)
		if (mRequest != null) {
			String comonCd = defaultIfBlank(saveMap.get("comonCd"), DEFAULT_COMON_CD);
			List<MultipartFile> draftFiles = collectNonEmptyFiles(mRequest, "draftFiles", "files");
			if (!draftFiles.isEmpty()) {
				Map<String, String> draftParam = new HashMap<>();
				draftParam.put("fileTrgtTyp", FILE_TRGT_TYP_DRAFT);
				draftParam.put("fileTrgtKey", planDocNo);
				draftParam.put("coCd", coCd);
				draftParam.put("userId", profile.userId);
				draftParam.put("comonCd", comonCd);
				cm08Svc.uploadFile(draftParam, new ScopedFilesMultipartRequest(mRequest, draftFiles));
			}
			List<MultipartFile> apprFiles = collectNonEmptyFiles(mRequest, "apprFiles");
			if (!apprFiles.isEmpty()) {
				Map<String, String> apprParam = new HashMap<>();
				apprParam.put("fileTrgtTyp", FILE_TRGT_TYP_APPR);
				apprParam.put("fileTrgtKey", planDocNo);
				apprParam.put("coCd", coCd);
				apprParam.put("userId", profile.userId);
				apprParam.put("comonCd", comonCd);
				cm08Svc.uploadFile(apprParam, new ScopedFilesMultipartRequest(mRequest, apprFiles));
			}
		}

		// 등록완료(GM02STS02) 시 첨부파일 1건 이상 존재 여부 서버 측 최종 검증
		if (STS_REG.equals(docStsCd)) {
			Map<String, String> fCheck = new HashMap<>();
			fCheck.put("planDocNo", planDocNo);
			List<Map<String, Object>> currentFiles = gm02Mapper.selectPlanFileList(fCheck);
			if (currentFiles == null || currentFiles.isEmpty()) {
				throw new IllegalStateException("등록완료 처리 시 첨부파일을 1개 이상 등록해야 합니다. (파일 없이 저장하려면 임시저장을 선택하세요.)");
			}
		}

		Map<String, Object> result = new LinkedHashMap<>();
		result.put("resultCode", 200);
		result.put("resultMessage", "U".equals(actionType) ? "수정되었습니다." : "저장되었습니다.");
		result.put("planDocNo", planDocNo);
		return result;
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public Map<String, Object> deletePlanDoc(Map<String, String> paramMap) {
		Map<String, String> reqMap = new HashMap<>(paramMap != null ? paramMap : Collections.<String, String>emptyMap());
		UserAccessProfile profile = loadUserAccessProfile(reqMap.get("userId"));
		String planDocNo = trimToEmpty(reqMap.get("planDocNo"));
		if (planDocNo.isEmpty()) {
			throw new IllegalStateException("삭제할 문서번호가 누락되었습니다.");
		}

		// DB 변경 직전 실시간 Final Pre-Check
		Map<String, Object> existing = gm02Mapper.selectPlanDocDetail(reqMap);
		if (existing == null || existing.isEmpty()) {
			throw new IllegalStateException("이미 삭제되었거나 존재하지 않는 자료입니다.");
		}
		String curSts = strVal(existing.get("docStsCd"));
		if (STS_REQ.equals(curSts) || STS_APP.equals(curSts)) {
			throw new IllegalStateException("결재가 진행 중이거나 완료된 자료는 삭제할 수 없습니다.");
		}
		String writerId = strVal(existing.get("writerId"));
		if (!profile.allView && !profile.userId.equalsIgnoreCase(writerId)) {
			throw new IllegalStateException("본인이 작성한 자료만 삭제할 수 있습니다. (관리자/임원 제외)");
		}

		// 소속 첨부파일 일괄 삭제
		List<Map<String, Object>> files = gm02Mapper.selectPlanFileList(reqMap);
		if (files != null) {
			for (Map<String, Object> file : files) {
				String fileKey = strVal(file.get("fileKey"));
				if (!fileKey.isEmpty()) {
					cm08Svc.deleteFile(fileKey);
				}
			}
		}

		int deleted = gm02Mapper.deletePlanDoc(reqMap);
		if (deleted <= 0) {
			throw new IllegalStateException("삭제 처리에 실패했습니다.");
		}

		Map<String, Object> result = new LinkedHashMap<>();
		result.put("resultCode", 200);
		result.put("resultMessage", "삭제되었습니다.");
		result.put("planDocNo", planDocNo);
		return result;
	}

	@Override
	public Map<String, Object> selectTargetDeptManageData(Map<String, String> paramMap) {
		Map<String, String> query = new HashMap<>(paramMap != null ? paramMap : Collections.<String, String>emptyMap());
		UserAccessProfile profile = loadUserAccessProfile(query.get("userId"));
		if (!profile.allView) {
			throw new IllegalStateException("사업계획 작성 대상부서 관리는 임원 또는 사업계획 관리자만 가능합니다.");
		}
		String coCd = trimToEmpty(query.get("coCd"));
		query.put("coCd", coCd);

		List<Map<String, Object>> allDeptList = gm02Mapper.selectAllDeptHierarchy(query);
		List<Map<String, Object>> targetDeptList = gm02Mapper.selectManageTargetDeptList(query);
		boolean isFallback = false;
		if (targetDeptList == null || targetDeptList.isEmpty()) {
			isFallback = true;
			query.put("isAllView", "Y");
			query.put("useCustomDept", "N");
			targetDeptList = gm02Mapper.selectTargetDeptList(query);
		}

		Map<String, Object> res = new LinkedHashMap<>();
		res.put("coCd", coCd);
		res.put("allDeptList", allDeptList != null ? allDeptList : Collections.emptyList());
		res.put("targetDeptList", targetDeptList != null ? targetDeptList : Collections.emptyList());
		res.put("isFallback", isFallback ? "Y" : "N");
		return res;
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	@SuppressWarnings("unchecked")
	public Map<String, Object> saveTargetDeptList(Map<String, Object> paramMap) {
		Map<String, Object> reqMap = (paramMap != null) ? paramMap : Collections.<String, Object>emptyMap();
		UserAccessProfile profile = loadUserAccessProfile(strVal(reqMap.get("userId")));
		if (!profile.allView) {
			throw new IllegalStateException("사업계획 작성 대상부서 관리는 임원 또는 사업계획 관리자만 가능합니다.");
		}

		String scopeCoCd = trimToEmpty(strVal(reqMap.get("coCd")));
		Object rawList = reqMap.get("deptList");
		if (!(rawList instanceof List)) {
			throw new IllegalStateException("저장할 대상부서 목록이 올바르지 않습니다.");
		}
		List<Map<String, Object>> deptList = (List<Map<String, Object>>) rawList;
		if (deptList.isEmpty()) {
			throw new IllegalStateException("사업계획 작성 대상부서를 1개 이상 선택해 주십시오.");
		}

		// 중복 부서 제거 및 정합성 검증 (부서코드 접두어 기반 회사코드 GUN/TRN 자동 부여)
		List<Map<String, String>> cleaned = new ArrayList<>();
		Set<String> seen = new HashSet<>();
		int seq = 10;
		for (Map<String, Object> item : deptList) {
			if (item == null) {
				continue;
			}
			String deptId = strVal(item.get("deptId"));
			String deptNm = strVal(item.get("deptNm"));
			if (deptId.isEmpty() || !seen.add(deptId)) {
				continue;
			}
			String rowCoCd = deriveCoCdFromDeptId(deptId, defaultIfBlank(strVal(item.get("coCd")), scopeCoCd));
			Map<String, String> row = new HashMap<>();
			row.put("codeId", "GM02DEPT_" + deptId);
			row.put("deptId", deptId);
			row.put("deptNm", deptNm.isEmpty() ? deptId : deptNm);
			row.put("coCd", rowCoCd);
			row.put("sortNo", String.valueOf(seq));
			row.put("userId", profile.userId);
			row.put("pgmId", "GM0201P02");
			cleaned.add(row);
			seq += 10;
		}
		if (cleaned.isEmpty()) {
			throw new IllegalStateException("유효한 대상부서가 없습니다. 1개 이상 선택해 주십시오.");
		}

		Map<String, String> baseParam = new HashMap<>();
		baseParam.put("coCd", scopeCoCd);
		baseParam.put("userId", profile.userId);
		baseParam.put("pgmId", "GM0201P02");

		gm02Mapper.ensureTargetDeptRootCode(baseParam);
		gm02Mapper.deactivateTargetDeptCodes(baseParam);
		for (Map<String, String> row : cleaned) {
			gm02Mapper.mergeTargetDeptCode(row);
		}

		Map<String, Object> result = new LinkedHashMap<>();
		result.put("resultCode", 200);
		result.put("resultMessage", "사업계획 작성 대상부서 " + cleaned.size() + "건이 저장되었습니다.");
		return result;
	}

	@Override
	public void downloadPlanFile(String fileKey, String fallbackUserId, HttpServletRequest request, HttpServletResponse response) throws Exception {
		UserAccessProfile profile = loadUserAccessProfile(fallbackUserId);
		String safeKey = trimToEmpty(fileKey);
		if (safeKey.isEmpty()) {
			response.sendError(HttpServletResponse.SC_BAD_REQUEST, "파일 키가 누락되었습니다.");
			return;
		}

		Map<String, String> q = new HashMap<>();
		q.put("fileKey", safeKey);
		Map<String, String> fileInfo = gm02Mapper.selectPlanFileInfo(q);
		if (fileInfo == null || fileInfo.isEmpty()) {
			response.sendError(HttpServletResponse.SC_NOT_FOUND, "첨부파일 정보를 찾을 수 없습니다.");
			return;
		}

		String planDocNo = trimToEmpty(fileInfo.get("fileTrgtKey"));
		Map<String, String> docQ = new HashMap<>();
		docQ.put("planDocNo", planDocNo);
		Map<String, Object> doc = gm02Mapper.selectPlanDocDetail(docQ);
		if (doc == null || !canViewDoc(profile, doc)) {
			response.sendError(HttpServletResponse.SC_FORBIDDEN, "해당 첨부파일에 대한 열람/다운로드 권한이 없습니다.");
			return;
		}

		File physicalFile = resolveSafePhysicalFile(fileInfo.get("filePath"), safeKey, fileInfo.get("fileName"));
		if (physicalFile == null || !physicalFile.exists() || !physicalFile.isFile()) {
			response.sendError(HttpServletResponse.SC_NOT_FOUND, "서버에 실제 파일이 존재하지 않습니다.");
			return;
		}

		String originName = defaultIfBlank(fileInfo.get("fileName"), "download.bin");
		String encodedName = URLEncoder.encode(originName, StandardCharsets.UTF_8.name()).replaceAll("\\+", "%20");
		response.setContentType("application/octet-stream");
		response.setHeader("Content-Disposition", "attachment; filename=\"" + encodedName + "\"; filename*=UTF-8''" + encodedName);
		response.setContentLengthLong(physicalFile.length());

		try (InputStream in = new BufferedInputStream(new FileInputStream(physicalFile));
			 OutputStream out = response.getOutputStream()) {
			byte[] buffer = new byte[8192];
			int len;
			while ((len = in.read(buffer)) != -1) {
				out.write(buffer, 0, len);
			}
			out.flush();
		}
	}

	@Override
	public void downloadPlanBundleZip(Map<String, Object> paramMap, HttpServletRequest request, HttpServletResponse response) throws Exception {
		Map<String, Object> reqMap = (paramMap != null) ? new HashMap<>(paramMap) : new HashMap<>();
		UserAccessProfile profile = loadUserAccessProfile(strVal(reqMap.get("userId")));

		List<String> planDocNos = parsePlanDocNos(reqMap.get("planDocNos"));
		String planYy = strVal(reqMap.get("planYy"));
		String coCd = strVal(reqMap.get("coCd"));
		String deptId = strVal(reqMap.get("deptId"));
		String docTypeCd = strVal(reqMap.get("docTypeCd"));
		String planMm = strVal(reqMap.get("planMm"));

		if (planDocNos.isEmpty() && planYy.isEmpty()) {
			response.sendError(HttpServletResponse.SC_BAD_REQUEST, "일괄 다운로드할 문서 또는 사업연도를 선택해 주십시오.");
			return;
		}

		Map<String, Object> query = new HashMap<>();
		query.put("coCd", coCd);
		query.put("planYy", planYy);
		query.put("deptId", deptId);
		query.put("docTypeCd", docTypeCd);
		query.put("planMm", planMm);
		if (!planDocNos.isEmpty()) {
			query.put("planDocNos", planDocNos);
		}
		query.put("loginUserId", profile.userId);
		query.put("isAllView", profile.allView ? "Y" : "N");
		query.put("userDeptId", profile.deptId);
		query.put("userViewDeptId", profile.viewDeptId);
		query.put("userDeptPrefix5", profile.deptPrefix5);

		List<Map<String, Object>> rows = gm02Mapper.selectBundleZipFiles(query);
		if (rows == null || rows.isEmpty()) {
			response.sendError(HttpServletResponse.SC_NOT_FOUND, "다운로드 가능한 첨부파일이 없습니다.");
			return;
		}

		// 이중 권한 방어: 반환된 각 행이 실제로 열람 권한 범위 내인지 Java 레벨 재검증
		List<Map<String, Object>> authorizedRows = new ArrayList<>();
		for (Map<String, Object> row : rows) {
			if (canViewDoc(profile, row)) {
				authorizedRows.add(row);
			}
		}
		if (authorizedRows.isEmpty()) {
			response.sendError(HttpServletResponse.SC_FORBIDDEN, "열람 권한이 있는 첨부파일이 없습니다.");
			return;
		}

		String zipBaseName = "사업계획_산출물_" + (planYy.isEmpty() ? "일괄" : planYy + "년") + ".zip";
		String encodedZip = URLEncoder.encode(zipBaseName, StandardCharsets.UTF_8.name()).replaceAll("\\+", "%20");
		response.setContentType("application/zip");
		response.setHeader("Content-Disposition", "attachment; filename=\"" + encodedZip + "\"; filename*=UTF-8''" + encodedZip);

		Set<String> usedEntryNames = new HashSet<>();
		int zippedCount = 0;

		try (ZipOutputStream zos = new ZipOutputStream(response.getOutputStream(), StandardCharsets.UTF_8)) {
			byte[] buffer = new byte[8192];
			for (Map<String, Object> row : authorizedRows) {
				String fileKey = strVal(row.get("fileKey"));
				String filePath = strVal(row.get("filePath"));
				String fileName = strVal(row.get("fileName"));
				File physicalFile = resolveSafePhysicalFile(filePath, fileKey, fileName);
				if (physicalFile == null || !physicalFile.exists() || !physicalFile.isFile()) {
					logger.warn("[GM02 ZIP] 물리 파일 누락 스킵: fileKey={}", fileKey);
					continue;
				}

				String yyFolder = sanitizePathPart(defaultIfBlank(strVal(row.get("planYy")), "기타")) + "년";
				String deptFolder = sanitizePathPart(defaultIfBlank(strVal(row.get("deptNm")), strVal(row.get("deptId"))));
				String typeNm = sanitizePathPart(defaultIfBlank(strVal(row.get("docTypeNm")), strVal(row.get("docTypeCd"))));
				String mm = strVal(row.get("planMm"));
				String typeFolder = ("00".equals(mm) || mm.isEmpty()) ? typeNm : (typeNm + "_" + mm + "월");
				String kindFolder = sanitizePathPart(defaultIfBlank(strVal(row.get("fileKindNm")), "부서점검본"));
				String cleanFileName = sanitizeFileName(defaultIfBlank(fileName, fileKey + ".bin"));

				String entryPath = deduplicateEntryPath(yyFolder + "/" + deptFolder + "/" + typeFolder + "/" + kindFolder + "/" + cleanFileName, usedEntryNames);
				zos.putNextEntry(new ZipEntry(entryPath));
				try (InputStream in = new BufferedInputStream(new FileInputStream(physicalFile))) {
					int len;
					while ((len = in.read(buffer)) != -1) {
						zos.write(buffer, 0, len);
					}
				}
				zos.closeEntry();
				zippedCount++;
			}
			if (zippedCount == 0) {
				zos.putNextEntry(new ZipEntry("안내.txt"));
				zos.write("선택한 문서에 서버 실물 첨부파일이 존재하지 않습니다.".getBytes(StandardCharsets.UTF_8));
				zos.closeEntry();
			}
			zos.finish();
		}
	}

	private void deleteOwnedFiles(String planDocNo, List<String> deleteKeys) {
		if (deleteKeys == null || deleteKeys.isEmpty()) {
			return;
		}
		Map<String, String> q = new HashMap<>();
		q.put("planDocNo", planDocNo);
		List<Map<String, Object>> ownedFiles = gm02Mapper.selectPlanFileList(q);
		Set<String> ownedKeySet = new HashSet<>();
		if (ownedFiles != null) {
			for (Map<String, Object> f : ownedFiles) {
				ownedKeySet.add(strVal(f.get("fileKey")));
			}
		}
		for (String key : deleteKeys) {
			if (ownedKeySet.contains(key)) {
				cm08Svc.deleteFile(key);
			}
		}
	}

	private File resolveSafePhysicalFile(String filePath, String fileKey, String fileName) {
		if (trimToEmpty(filePath).isEmpty() || trimToEmpty(fileKey).isEmpty() || trimToEmpty(fileName).isEmpty()) {
			return null;
		}
		try {
			Path baseDir = Paths.get(uploadDir).toAbsolutePath().normalize();
			Path candidate = Paths.get(filePath, fileKey + "_" + fileName).toAbsolutePath().normalize();
			if (!candidate.startsWith(baseDir)) {
				logger.warn("[GM02] 허용 업로드 경로 이탈 차단: fileKey={}", fileKey);
				return null;
			}
			return candidate.toFile();
		} catch (Exception e) {
			logger.warn("[GM02] 파일 경로 해석 오류: fileKey={}", fileKey);
			return null;
		}
	}

	private List<String> parseDeleteFileKeys(String json) {
		String trimmed = trimToEmpty(json);
		if (trimmed.isEmpty()) {
			return Collections.emptyList();
		}
		String[] arr = new Gson().fromJson(trimmed, String[].class);
		if (arr == null || arr.length == 0) {
			return Collections.emptyList();
		}
		List<String> keys = new ArrayList<>();
		for (String s : arr) {
			String k = trimToEmpty(s);
			if (!k.isEmpty()) {
				keys.add(k);
			}
		}
		return keys;
	}

	@SuppressWarnings("unchecked")
	private List<String> parsePlanDocNos(Object raw) {
		if (raw == null) {
			return Collections.emptyList();
		}
		List<String> list = new ArrayList<>();
		if (raw instanceof List) {
			for (Object o : (List<Object>) raw) {
				String v = strVal(o);
				if (!v.isEmpty()) {
					list.add(v);
				}
			}
		} else {
			String s = strVal(raw);
			if (!s.isEmpty()) {
				if (s.startsWith("[")) {
					String[] arr = new Gson().fromJson(s, String[].class);
					if (arr != null) {
						for (String item : arr) {
							String v = trimToEmpty(item);
							if (!v.isEmpty()) {
								list.add(v);
							}
						}
					}
				} else {
					for (String item : s.split(",")) {
						String v = trimToEmpty(item);
						if (!v.isEmpty()) {
							list.add(v);
						}
					}
				}
			}
		}
		return list;
	}

	private String deduplicateEntryPath(String basePath, Set<String> used) {
		if (used.add(basePath)) {
			return basePath;
		}
		int slashIdx = basePath.lastIndexOf('/');
		String dir = (slashIdx >= 0) ? basePath.substring(0, slashIdx + 1) : "";
		String name = (slashIdx >= 0) ? basePath.substring(slashIdx + 1) : basePath;
		int dotIdx = name.lastIndexOf('.');
		String stem = (dotIdx > 0) ? name.substring(0, dotIdx) : name;
		String ext = (dotIdx > 0) ? name.substring(dotIdx) : "";
		int seq = 1;
		while (true) {
			String candidate = dir + stem + "(" + seq + ")" + ext;
			if (used.add(candidate)) {
				return candidate;
			}
			seq++;
		}
	}

	private String sanitizePathPart(String raw) {
		String s = trimToEmpty(raw).replaceAll("[\\\\/:*?\"<>|]", "_").replace("..", "_");
		return s.isEmpty() ? "미지정" : s;
	}

	private String sanitizeFileName(String raw) {
		String s = trimToEmpty(raw).replaceAll("[\\\\/:*?\"<>|]", "_");
		while (s.startsWith(".")) {
			s = s.substring(1);
		}
		return s.isEmpty() ? "file.bin" : s;
	}

	private String strVal(Object obj) {
		return obj == null ? "" : String.valueOf(obj).trim();
	}

	private String trimToEmpty(String s) {
		return s == null ? "" : s.trim();
	}

	private List<MultipartFile> collectNonEmptyFiles(MultipartHttpServletRequest mRequest, String... paramNames) {
		List<MultipartFile> result = new ArrayList<>();
		if (mRequest == null || paramNames == null) {
			return result;
		}
		for (String name : paramNames) {
			List<MultipartFile> list = mRequest.getFiles(name);
			if (list != null) {
				for (MultipartFile mf : list) {
					if (mf != null && !mf.isEmpty()) {
						result.add(mf);
					}
				}
			}
		}
		return result;
	}

	/**
	 * 공용 CM08Svc.uploadFile(Map, MultipartHttpServletRequest)이 "files" 파라미터만 조회하는 규격을
	 * 그대로 준수하면서 부서점검본(draftFiles)과 결재완료본(apprFiles)을 분리 전달하기 위한 경량 래퍼.
	 */
	private static final class ScopedFilesMultipartRequest extends HttpServletRequestWrapper implements MultipartHttpServletRequest {
		private final MultipartHttpServletRequest delegate;
		private final List<MultipartFile> scopedFiles;

		private ScopedFilesMultipartRequest(MultipartHttpServletRequest delegate, List<MultipartFile> scopedFiles) {
			super(delegate);
			this.delegate = delegate;
			this.scopedFiles = scopedFiles != null ? scopedFiles : Collections.<MultipartFile>emptyList();
		}

		@Override
		public Iterator<String> getFileNames() {
			return Collections.singletonList("files").iterator();
		}

		@Override
		public MultipartFile getFile(String name) {
			if ("files".equals(name)) {
				return scopedFiles.isEmpty() ? null : scopedFiles.get(0);
			}
			return delegate.getFile(name);
		}

		@Override
		public List<MultipartFile> getFiles(String name) {
			if ("files".equals(name)) {
				return scopedFiles;
			}
			return delegate.getFiles(name);
		}

		@Override
		public Map<String, MultipartFile> getFileMap() {
			Map<String, MultipartFile> map = new LinkedHashMap<>();
			if (!scopedFiles.isEmpty()) {
				map.put("files", scopedFiles.get(0));
			}
			return map;
		}

		@Override
		public MultiValueMap<String, MultipartFile> getMultiFileMap() {
			MultiValueMap<String, MultipartFile> map = new LinkedMultiValueMap<>();
			for (MultipartFile mf : scopedFiles) {
				map.add("files", mf);
			}
			return map;
		}

		@Override
		public String getMultipartContentType(String paramOrFileName) {
			return delegate.getMultipartContentType(paramOrFileName);
		}

		@Override
		public HttpMethod getRequestMethod() {
			return delegate.getRequestMethod();
		}

		@Override
		public HttpHeaders getRequestHeaders() {
			return delegate.getRequestHeaders();
		}

		@Override
		public HttpHeaders getMultipartHeaders(String paramOrFileName) {
			return delegate.getMultipartHeaders(paramOrFileName);
		}

		@Override
		public Enumeration<String> getParameterNames() {
			return delegate.getParameterNames();
		}
	}

	private String defaultIfBlank(String s, String def) {
		String t = trimToEmpty(s);
		return t.isEmpty() ? def : t;
	}
}
