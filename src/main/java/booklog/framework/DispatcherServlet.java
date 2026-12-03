package booklog.framework;

import java.io.IOException;

import booklog.controller.Controller;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("*.do")
public class DispatcherServlet extends HttpServlet {

    private final HandlerMapping handlerMapping = new HandlerMapping();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String path = request.getServletPath();
        Controller controller = handlerMapping.getController(path);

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

        request.getRequestDispatcher(view).forward(request, response);
    }
}