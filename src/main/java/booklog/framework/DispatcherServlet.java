package booklog.framework;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;

import booklog.book.service.BookCoverStorage;
import booklog.controller.Controller;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("*.do")
@MultipartConfig(fileSizeThreshold = 0, maxFileSize = BookCoverStorage.MAX_BYTES + 128 * 1024,
        maxRequestSize = BookCoverStorage.MAX_BYTES + 256 * 1024)
public class DispatcherServlet extends HttpServlet {
    private static final Set<String> REPORT_DESTINATIONS = Set.of("/quotes.do", "/savedQuotes.do",
            "/quoteRanking.do", "/featuredQuotes.do", "/registeredBook.do", "/publicBook.do", "/publicReadingNote.do");

    private final HandlerMapping handlerMapping = new HandlerMapping();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String path = request.getServletPath();
        Controller controller = handlerMapping.getController(path);
        if (controller == null && handlerMapping.getPostController(path) != null) {
            response.setHeader("Allow", "POST");
            response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
            return;
        }
        if (REPORT_DESTINATIONS.contains(path)) {
            HttpSession session = request.getSession(false);
            if (session != null && Boolean.TRUE.equals(session.getAttribute("reportSubmitted"))) {
                session.removeAttribute("reportSubmitted");
                request.setAttribute("reportSubmitted", true);
            }
        }
        dispatch(controller, request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String path = request.getServletPath();
        Controller controller = handlerMapping.getPostController(path);
        if (controller == null && handlerMapping.getController(path) != null) {
            response.setHeader("Allow", "GET, HEAD");
            response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
            return;
        }
        request.setCharacterEncoding(StandardCharsets.UTF_8.name());
        dispatch(controller, request, response);
    }

    private void dispatch(Controller controller, HttpServletRequest request,
                          HttpServletResponse response) throws ServletException, IOException {
        if (controller == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        String view;
        try {
            view = controller.handleRequest(request, response);
        } catch (Exception e) {
            throw new ServletException(e);
        }

        if (view != null) {
            request.getRequestDispatcher(view).forward(request, response);
        }
    }
}
