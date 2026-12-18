package com.example.medibook;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;

// Explanation: this filter protects every private JSP/Servlet route,
// while login and register remain public.
@WebFilter({"/book", "/my-appointments", "/confirmation", "/doctor",
        "/doctors", "/slots", "/quote", "/cancel"})
public class AuthFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        // Cast to HTTP-specific request/response to access session and redirect
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        // Check if a session already exists (false = do not create a new one)
        HttpSession session = req.getSession(false);
        boolean isLoggedIn = (session != null && session.getAttribute("patient_id") != null);

        if (isLoggedIn) {
            // User is logged in: pass the request to the next step (Servlet/JSP)
            chain.doFilter(request, response);
        } else {
            // Not logged in: block access and redirect to login page
            resp.sendRedirect(req.getContextPath() + "/login");
        }
    }
}