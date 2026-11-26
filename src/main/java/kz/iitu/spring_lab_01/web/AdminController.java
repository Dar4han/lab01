package kz.iitu.spring_lab_01.web;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private final JdbcTemplate jdbcTemplate;

    public AdminController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public String users(Model model) {
        List<Map<String, Object>> rows = lowerKeys(jdbcTemplate.queryForList(
                "select username, password_hash from app_user order by username"));
        List<Map<String, Object>> roles = lowerKeys(jdbcTemplate.queryForList(
                "select u.username, r.role from app_user u join user_role r on r.user_id = u.id order by u.username, r.role"));
        model.addAttribute("title", "Administration");
        model.addAttribute("query", "select username, password_hash from app_user");
        model.addAttribute("rows", rows);
        model.addAttribute("roles", roles);
        return "admin/users";
    }

    private static List<Map<String, Object>> lowerKeys(List<Map<String, Object>> rows) {
        List<Map<String, Object>> normalized = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> copy = new LinkedHashMap<>();
            row.forEach((key, value) -> copy.put(key.toLowerCase(), value));
            normalized.add(copy);
        }
        return normalized;
    }
}
