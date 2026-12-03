<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="java.util.List, java.util.Map, com.example.medibook.Html" %>
<%
    String doctorName = (String) request.getAttribute("doctorName");
    if (doctorName == null) {
        response.sendRedirect(request.getContextPath() + "/doctors");
        return;
    }
    Map<String, List<Map<String, String>>> slotsByDate = (Map<String, List<Map<String, String>>>) request.getAttribute("slotsByDate");
    String bookPath = "/book";
    String pageTitle = "Free slots with " + doctorName;
%>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<p><a class="plain" href="<%= request.getContextPath() %>/doctors">Back to all doctors</a></p>

<h1><%= Html.esc(doctorName) %></h1>
<p class="lead"><%= Html.esc(request.getAttribute("doctorSpecialty")) %>, room <%= Html.esc(request.getAttribute("doctorRoom")) %>.
  Consultation fee: <%= Html.esc(request.getAttribute("doctorFee")) %>.
  You will see your final price before you confirm.</p>

<% if (slotsByDate.isEmpty()) { %>
  <p class="empty">This doctor has no free slots right now.
    <a href="<%= request.getContextPath() %>/doctors">Choose another doctor</a></p>
<% } else { %>
  <% for (Map.Entry<String, List<Map<String, String>>> day : slotsByDate.entrySet()) { %>
    <section class="day">
      <h2><%= Html.esc(Html.friendlyDate(day.getKey())) %></h2>
      <ul class="times">
        <% for (Map<String, String> s : day.getValue()) { %>
          <li><a class="time" href="<%= request.getContextPath() %><%= bookPath %>?doctor_id=<%= request.getAttribute("doctorId") %>&amp;slot_id=<%= Html.esc(s.get("slot_id")) %>"><%= Html.esc(s.get("start_time")) %></a></li>
        <% } %>
      </ul>
    </section>
  <% } %>
<% } %>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
