package booklog.framework;

import java.util.HashMap;
import java.util.Map;

import booklog.controller.Controller;
import booklog.controller.LoginController;

public class HandlerMapping {

    private final Map<String, Controller> mappings = new HashMap<>();

    public HandlerMapping() {
        mappings.put("/login.do", new LoginController());
    }

    public Controller getController(String path) {
        return mappings.get(path);
    }
}