package itgeo.interceptor;

import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public class LoginInterceptor implements HandlerInterceptor {

	// 구청 = 현장조사, 시청 demo = 현황관리 (2026-12-01). 현황관리 전용 계정(MemberTO.isOverviewUser)은 보기만 한다.
	//  - 주소를 직접 쳐도 못 들어가는 화면 : 방문 리스트 · 보관함
	//  - 저장 요청(POST)은 아래 목록만 통과 : 대시보드(이어서 보기 · 월간 보고서) · 데이터 업데이트 · AI 보고서 · 모바일 로그아웃.
	//    그 밖의 저장(보관함, 리스트 만들기 · 고치기 · 지우기, 방문 추천, 확인 완료, 일정, 부서 이관, 메모, 모바일 기록)은 전부 막는다
	private static final java.util.Set<String> OVERVIEW_BLOCKED_PAGES = java.util.Set.of(
			"fieldlist.do", "fieldedit.do", "fielddetail.do", "archive.do");
	private static final java.util.List<String> OVERVIEW_POST_OK = java.util.List.of(
			"/api/dashboard/", "/api/dataupdate/", "/api/report/", "/api/mobile/logout.do");

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
			throws Exception {
		//session에서 loginMember를 가져온다. 있으면 true 리턴 없으면 loginform으로 redirect
		HttpSession session = request.getSession();
		Object loginMember = session.getAttribute("loginMember");
		// [테스트 환경] 계정 정보(비밀번호 칸 포함)가 통째로 콘솔 로그에 찍히던 줄을 뺐다. 실제 반영 여부는 보고서 06 참고
		if(loginMember != null) {
			request.setAttribute("scoreModelB", itgeo.to.AnalysisCriteriaTO.modelBConfig());   // JSP 공통 : 점수 모델 B 면 true (저장 점수 산식 표시 등)
			// 현황관리 전용 계정 : 막힌 화면 · 저장 요청은 화면이면 대시보드로, API 면 403 + {ok:false}
			if (loginMember instanceof itgeo.to.MemberTO && ((itgeo.to.MemberTO) loginMember).isOverviewUser()) {
				String uri = request.getRequestURI();
				String method = request.getMethod();
				boolean read = "GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method) || "OPTIONS".equalsIgnoreCase(method);
				boolean blocked = OVERVIEW_BLOCKED_PAGES.contains(uri.substring(uri.lastIndexOf('/') + 1))
						|| (!read && OVERVIEW_POST_OK.stream().noneMatch(uri::contains));
				if (blocked) {
					if (uri.contains("/api/")) {
						response.setStatus(HttpServletResponse.SC_FORBIDDEN);
						response.setContentType("application/json;charset=UTF-8");
						response.getWriter().write("{\"ok\":false,\"readOnly\":true,\"msg\":\"현황관리 계정은 보기만 할 수 있습니다. 저장과 수정은 구청 계정에서 합니다.\"}");
					} else {
						response.sendRedirect(request.getContextPath() + "/dashboard.do");
					}
					return false;
				}
			}
			return true;
		}
		// JSON API(api/...do, 모바일 앱 포함)는 로그인 화면으로 보내지 않고 401 + {ok:false}
		if (request.getRequestURI().contains("/api/")) {
			response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
			response.setContentType("application/json;charset=UTF-8");
			response.getWriter().write("{\"ok\":false,\"login\":false,\"msg\":\"로그인이 필요합니다.\"}");
			return false;
		}
		String contextPath = request.getContextPath();
		response.sendRedirect(contextPath + "/loginform.do");
		return false;

	}
}
