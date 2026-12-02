package com.example.medibook;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;

// Handles user logout at /logout
@WebServlet("/logout")
public class LogoutServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        // Get existing session without creating a new one
        HttpSession session = req.getSession(false);
        if (session != null) {
            // Destroy the session and clear all stored attributes (patient_id, etc.)
            session.invalidate();
        }
        // Redirect user back to the login page
        resp.sendRedirect(req.getContextPath() + "/login");
    }
}