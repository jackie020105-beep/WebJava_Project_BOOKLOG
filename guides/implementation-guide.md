# BOOKLOG 기능 구현 가이드

이 문서는 BOOKLOG의 Servlet/JSP, JDBC, Oracle 구현에 공통으로 적용하는 규칙을 정리한다. 기능별 입력 항목, 처리 조건, 정상 결과와 예외는 요구사항·기능명세서, 화면설계서, 테이블 정의서를 따른다. 커밋 메시지 형식은 [커밋 메시지 정책](commit-policy.md)을 따른다.

## 1. 요청 처리와 계층별 역할

`*.do` 요청은 `DispatcherServlet`이 받고, `HandlerMapping`에 등록된 Controller로 전달한다. Controller가 반환한 JSP 경로는 `DispatcherServlet`에서 `forward`로 처리한다.

| 구성 요소 | 역할 |
| --- | --- |
| `DispatcherServlet` | 요청 경로를 확인하고 Controller를 호출하며 응답 화면으로 전달한다. |
| `HandlerMapping` | 요청 경로와 Controller의 연결을 관리한다. |
| `Controller` | 요청 파라미터와 세션을 읽고, Service의 결과에 따라 화면 이동이나 오류 응답을 결정한다. |
| `Service` | 회독 상태·날짜 규칙, 본인 기록 확인 등 기능 규칙과 트랜잭션의 범위를 정한다. |
| `DAO` | JDBC로 SQL을 실행하고 조회 결과를 VO로 변환한다. |
| `VO` | 회원, 도서, 회독 등 기능에 필요한 데이터를 전달한다. |
| `JSP` | 요청에 담긴 데이터를 EL·JSTL로 표시한다. 사용자 입력을 출력할 때는 문맥에 맞게 이스케이프한다. |

## 2. 패키지와 이름

- Java 기본 패키지는 `kr.ac.kopo.booklog`를 사용한다. 공통 요청 처리는 `framework`, 요청별 처리는 `controller`에 둔다.
- `member`, `book`, `shelf`, `reading`, `post`, `admin` 등 기능별 패키지를 쓰고, 필요에 따라 `vo`, `dao`, `service`로 나눈다.
- 예를 들어 회원 기능에는 `LoginController`, `MemberService`, `MemberServiceImpl`, `MemberDAO`, `MemberDAOImpl`, `MemberVO`를 사용한다.
- JSP는 `src/main/webapp` 아래 기능별 폴더에 둔다. 로그인 폼은 `member/loginForm.jsp`에 둔다.

## 3. URL과 화면 이동

- 화면 표시와 조회에는 GET, 등록·수정·삭제 등 상태를 바꾸는 요청에는 POST를 사용한다.
- `GET /login.do`는 `LoginController`를 거쳐 로그인 폼을 표시한다. 회원 인증을 구현할 때 `POST /loginProcess.do`를 연결한다.
- JSP의 링크와 폼 주소에는 `${pageContext.request.contextPath}`를 사용해 프로젝트 경로가 달라져도 동작하게 한다.
- 같은 요청에서 JSP를 표시할 때는 `request.setAttribute()`로 화면 데이터를 전달한다. 등록·수정·삭제가 성공하면 조회 URL로 리다이렉트해 새로고침으로 같은 요청이 다시 제출되는 것을 막는다.

## 4. 입력 검증, 로그인과 권한

- 필수 입력, 길이, 형식은 서버에서 검증한다. 화면의 JavaScript 검증은 입력을 돕는 용도로 사용한다.
- 로그인한 회원의 식별정보와 역할은 서버 세션에서 확인한다. 로그인 처리 후에는 비밀번호를 세션이나 로그에 남기지 않는다.
- 개인 서재·회독·비공개 글을 조회하거나 변경할 때는 세션의 회원 ID로 소유권을 검증한다. 관리자 요청은 서버에서 관리자 역할을 검증한다.
- 잘못된 입력, 조회 결과 없음, 접근 권한 부족, DB 오류는 각각 상황에 맞게 처리한다. 사용자에게는 기능명세에 맞는 메시지를 보여주고 내부 오류 내용은 서버 로그에서 확인한다.

## 5. Oracle과 외부 API

- SQL과 실행 코드는 DAO에 둔다. 입력값은 `PreparedStatement`의 파라미터로 전달하고, 사용한 `ResultSet`, `PreparedStatement`, `Connection`은 작업 후 닫는다.
- 여러 DB 변경이 함께 완료돼야 하는 기능은 한 트랜잭션에서 처리한다. 같은 JDBC 연결을 사용하고, 오류가 나면 롤백한다.
- YES24 요청은 Java 서버에서 처리한다. API 검색과 내 서재 저장은 각각의 요청으로 처리하며, API 키와 DB 접속 비밀번호는 소스 코드와 Git 커밋에 올리지 않는다.

## 6. 기능 완료 확인

- 이슈에서 기능 범위와 관련 설계를 확인한다. 설계와 다른 동작이 필요하면 해당 이슈에 변경 이유를 기록한다.
- 브라우저에서 정상 흐름과 해당 기능의 대표 예외를 확인한다. 예를 들어 서재에서는 빈 목록, 정상 조회, 다른 회원의 서재 접근을 확인한다.
- 이슈의 완료 기준을 확인하고 결과를 기록한다. 커밋 메시지에는 실제 이슈 번호를 넣는다. 예시 `feat: 로그인 화면 요청과 JSP 연결 (#8)`
