<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="java.util.List, java.util.Map, java.util.Set, com.example.medibook.Html" %>
<%
    // Redirect back to /doctors if the doctors list attribute is missing
    List doctors = (List) request.getAttribute("doctors");
    if (doctors == null) {
        response.sendRedirect(request.getContextPath() + "/doctors");
        return;
    }

    // Read available specialties and the currently selected specialty filter
    Set specialties = (Set) request.getAttribute("specialties");
    String selected = (String) request.getAttribute("selectedSpecialty");
    if (selected == null) {
        selected = "";
    }
    String pageTitle = "Doctors";
%>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<!-- Link shared stylesheet so doctor listings match the unified UI theme -->
<link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">

<!-- Main container for doctor specialty filter and directory list -->
<div class="container">
    <!-- Page heading and subtitle -->
    <h1>Our doctors</h1>
    <p class="lead" style="margin-bottom: 20px; text-align: center;">Choose a doctor to see the free time slots.</p>

    <!-- GET filter form to narrow doctors by specialty -->
    <form class="filter" method="get" action="<%= request.getContextPath() %>/doctors">
        <label for="specialty">Specialty</label>
        <select id="specialty" name="specialty">
            <option value="">All specialties</option>
            <%
                if (specialties != null) {
                    for (Object spObj : specialties) {
                        String sp = spObj != null ? spObj.toString() : "";
            %>
            <option value="<%= Html.esc(sp) %>"<%= sp.equals(selected) ? " selected" : "" %>><%= Html.esc(sp) %></option>
            <%
                    }
                }
            %>
        </select>
        <button type="submit" class="btn btn-sm">Filter</button>
        <% if (!selected.isEmpty()) { %>
        <a class="plain" href="<%= request.getContextPath() %>/doctors" style="margin-left: 10px;">Show all doctors</a>
        <% } %>
    </form>

    <% if (doctors.isEmpty()) { %>
    <!-- Empty state when no doctors match the selected specialty -->
    <p class="empty" style="text-align: center; margin-top: 20px;">No doctors found for <strong><%= Html.esc(selected) %></strong>.
        <a href="<%= request.getContextPath() %>/doctors">Show all doctors</a></p>
    <% } else { %>
    <!-- Directory list of doctors with room, consultation fee, and free slots link -->
    <ul class="doctor-list" style="list-style: none; margin-top: 20px;">
        <%
            for (Object dObj : doctors) {
                Map d = (Map) dObj;
                String doctorIdVal = d.get("doctor_id") != null ? d.get("doctor_id").toString() : "";
                String nameVal = d.get("name") != null ? d.get("name").toString() : "";
                String specialtyVal = d.get("specialty") != null ? d.get("specialty").toString() : "";
                String roomVal = d.get("room") != null ? d.get("room").toString() : "";
                String feeVal = d.get("fee") != null ? d.get("fee").toString() : "";
        %>
        <li class="doctor-row" style="display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 12px; padding: 14px 0; border-bottom: 1px solid #e9ecef;">
            <div class="who">
                <span class="doctor-name" style="font-weight: 600;"><%= Html.esc(nameVal) %></span>
                <span class="muted" style="color: #6c757d; margin-left: 6px;"><%= Html.esc(specialtyVal) %></span>
            </div>
            <div class="room"><span class="muted" style="color: #6c757d;">Room</span> <%= Html.esc(roomVal) %></div>
            <div class="fee"><span class="muted" style="color: #6c757d;">Consultation</span> <%= Html.esc(feeVal) %></div>
            <a class="btn btn-sm" href="<%= request.getContextPath() %>/slots?doctor_id=<%= Html.esc(doctorIdVal) %>">View free slots</a>
        </li>
        <%
            }
        %>
    </ul>
    <% } %>
</div>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>