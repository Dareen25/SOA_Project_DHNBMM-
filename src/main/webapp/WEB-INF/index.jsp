<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="java.util.List, java.util.Map, java.util.Set, com.example.medibook.Html" %>
<%
    List<Map<String, String>> doctors = (List<Map<String, String>>) request.getAttribute("doctors");
    if (doctors == null) {
        response.sendRedirect(request.getContextPath() + "/doctors");
        return;
    }
    Set<String> specialties = (Set<String>) request.getAttribute("specialties");
    String selected = (String) request.getAttribute("selectedSpecialty");
    String pageTitle = "Doctors";
%>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<h1>Our doctors</h1>
<p class="lead">Choose a doctor to see the free time slots.</p>

<form class="filter" method="get" action="<%= request.getContextPath() %>/doctors">
  <label for="specialty">Specialty</label>
  <select id="specialty" name="specialty">
    <option value="">All specialties</option>
    <% for (String sp : specialties) { %>
      <option value="<%= Html.esc(sp) %>"<%= sp.equals(selected) ? " selected" : "" %>><%= Html.esc(sp) %></option>
    <% } %>
  </select>
  <button type="submit" class="btn">Filter</button>
  <% if (!selected.isEmpty()) { %>
    <a class="plain" href="<%= request.getContextPath() %>/doctors">Show all doctors</a>
  <% } %>
</form>

<% if (doctors.isEmpty()) { %>
  <p class="empty">No doctors found for <strong><%= Html.esc(selected) %></strong>.
    <a href="<%= request.getContextPath() %>/doctors">Show all doctors</a></p>
<% } else { %>
  <ul class="doctor-list">
    <% for (Map<String, String> d : doctors) { %>
      <li class="doctor-row">
        <div class="who">
          <span class="doctor-name"><%= Html.esc(d.get("name")) %></span>
          <span class="muted"><%= Html.esc(d.get("specialty")) %></span>
        </div>
        <div class="room"><span class="muted">Room</span> <%= Html.esc(d.get("room")) %></div>
        <div class="fee"><span class="muted">Consultation</span> <%= Html.esc(d.get("fee")) %></div>
        <a class="btn" href="<%= request.getContextPath() %>/slots?doctor_id=<%= Html.esc(d.get("doctor_id")) %>">View free slots</a>
      </li>
    <% } %>
  </ul>
<% } %>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>