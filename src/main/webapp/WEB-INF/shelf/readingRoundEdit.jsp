<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="java.time.LocalDate,booklog.shelf.vo.ShelfDetail" %>
<%!
    private String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private String dateValue(LocalDate date) {
        return date == null ? "" : date.toString();
    }
%>
<%
    ShelfDetail detail = (ShelfDetail) request.getAttribute("shelfDetail");
    ShelfDetail.Round round = (ShelfDetail.Round) request.getAttribute("selectedRound");
    boolean showSubmitted = request.getAttribute("roundEditError") != null;
    boolean anotherIncomplete = Boolean.TRUE.equals(request.getAttribute("anotherIncomplete"));
    String state = showSubmitted ? request.getParameter("readStatus") : round.readStatus();
    if (!"TO_READ".equals(state) && !"READING".equals(state) && !"COMPLETED".equals(state)) {
        state = round.readStatus();
    }
    String started = showSubmitted ? request.getParameter("startedOn") : dateValue(round.startedOn());
    String finished = showSubmitted ? request.getParameter("finishedOn") : dateValue(round.finishedOn());
    boolean completed = "COMPLETED".equals(state);
    boolean canStart = detail.canStartNextRound(round.roundId());
%>
<div class="round-edit">
    <p class="notice" role="status" ${empty requestScope.roundSaveNotice ? 'hidden' : ''}>${requestScope.roundSaveNotice}</p>
    <p class="error" role="alert">${requestScope.roundEditError}</p>
    <form id="round-edit" method="post" action="${pageContext.request.contextPath}/readingRoundUpdate.do">
        <input type="hidden" name="csrfToken" value="${requestScope.csrfToken}">
        <input type="hidden" name="shelfId" value="<%= detail.shelfId() %>">
        <input type="hidden" name="roundId" value="<%= round.roundId() %>">
        <div class="field-grid">
            <div class="field field-wide">
                <label for="read-status">독서 상태</label>
                <select class="control" id="read-status" name="readStatus"
                        <%= anotherIncomplete ? "aria-describedby=\"read-status-hint\"" : "" %>>
                    <option value="TO_READ" <%= "TO_READ".equals(state) ? "selected" : "" %>
                            <%= anotherIncomplete ? "disabled" : "" %>>읽기 전</option>
                    <option value="READING" <%= "READING".equals(state) ? "selected" : "" %>
                            <%= anotherIncomplete ? "disabled" : "" %>>읽는 중</option>
                    <option value="COMPLETED" <%= completed ? "selected" : "" %>>완독</option>
                </select>
                <% if (anotherIncomplete) { %>
                    <small class="hint" id="read-status-hint">다른 미완독 회독이 있어 이 회독의 상태는 완독으로 유지돼요.</small>
                <% } %>
            </div>
            <div class="field">
                <label for="started-on">읽기 시작일 (선택)</label>
                <input class="control" id="started-on" name="startedOn" type="date"
                       value="<%= escapeHtml(started) %>" max="${requestScope.roundDateLimit}">
            </div>
            <div class="field">
                <label for="finished-on">완독일 (선택)</label>
                <input class="control" id="finished-on" name="finishedOn" type="date"
                       value="<%= escapeHtml(finished) %>" max="${requestScope.roundDateLimit}"
                       aria-describedby="finish-hint" <%= completed ? "" : "disabled" %>>
                <small class="hint" id="finish-hint">완독 상태에서만 날짜를 선택할 수 있어요.</small>
            </div>
        </div>
        <p class="field-error section-gap" id="round-date-error" role="status"></p>
        <div class="actions">
            <% if (canStart) { %>
                <a class="button button-secondary" href="${pageContext.request.contextPath}/readingRoundStart.do?shelfId=<%= detail.shelfId() %>&amp;roundId=<%= round.roundId() %>">새 회독 시작</a>
            <% } else { %>
                <button class="button" type="button" aria-describedby="start-round-hint" disabled>새 회독 시작</button>
            <% } %>
            <a class="button button-secondary" href="${pageContext.request.contextPath}/myLibraryDetail.do?shelfId=<%= detail.shelfId() %>&amp;roundId=<%= round.roundId() %>">되돌리기</a>
            <button class="button" type="submit" id="save-round">저장</button>
        </div>
        <% if (!canStart) { %>
            <p class="hint" id="start-round-hint">가장 최근 회독이 완독이고 미완독 회독이 없을 때 시작할 수 있어요.</p>
        <% } %>
    </form>
</div>
<script>
    const form = document.querySelector("#round-edit");
    const state = document.querySelector("#read-status");
    const start = document.querySelector("#started-on");
    const finish = document.querySelector("#finished-on");
    const today = start.max;
    const error = document.querySelector("#round-date-error");
    const saveButton = document.querySelector("#save-round");

    function updateDates() {
        const completed = state.value === "COMPLETED";
        finish.disabled = !completed;
        if (!completed) {
            finish.value = "";
        }
        finish.min = start.value;
        start.max = finish.value && finish.value < today ? finish.value : today;

        let message = "";
        if (start.value > today || finish.value > today) {
            message = "미래 날짜는 선택할 수 없습니다.";
        } else if (start.value && finish.value && finish.value < start.value) {
            message = "완독일은 읽기 시작일과 같거나 이후여야 합니다.";
        }
        error.textContent = message;
        saveButton.disabled = !form.matches(":valid");
    }

    for (const date of [start, finish]) {
        date.addEventListener("keydown", function (event) {
            if (/^[0-9]$/.test(event.key)) {
                event.preventDefault();
            }
        });
        date.addEventListener("paste", event => event.preventDefault());
        date.addEventListener("drop", event => event.preventDefault());
    }
    form.addEventListener("input", updateDates);
    form.addEventListener("change", updateDates);
    updateDates();
</script>
