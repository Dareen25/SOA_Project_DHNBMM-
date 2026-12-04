<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="java.util.List, java.util.Map, com.example.medibook.Html" %>
<%
    // Redirect back to doctors list when doctorName is missing from request scope
    String doctorName = (String) request.getAttribute("doctorName");
    if (doctorName == null) {
        response.sendRedirect(request.getContextPath() + "/doctors");
        return;
    }

    // Read grouped free slots and booking route attributes without nested generics
    Map slotsByDate = (Map) request.getAttribute("slotsByDate");
    String bookPath = "/book";
    String pageTitle = "Free slots with " + doctorName;
%>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<!-- Link shared stylesheet so slot listings match the unified UI theme -->
<link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">

<!-- Main container for doctor details and available appointment slots -->
<div class="container">
    <!-- Back navigation link to all doctors -->
    <p style="margin-bottom: 14px;"><a class="plain" href="<%= request.getContextPath() %>/doctors">Back to all doctors</a></p>

    <!-- Doctor heading and summary details -->
    <h1><%= Html.esc(doctorName) %></h1>
    <p class="lead" style="margin-bottom: 20px; text-align: center;"><%= Html.esc(request.getAttribute("doctorSpecialty")) %>, room <%= Html.esc(request.getAttribute("doctorRoom")) %>.
        Consultation fee: <%= Html.esc(request.getAttribute("doctorFee")) %>.
        You will see your final price before you confirm.</p>

    <% if (slotsByDate == null || slotsByDate.isEmpty()) { %>
    <!-- Empty state when no free slots exist for this doctor -->
    <p class="empty" style="text-align: center;">This doctor has no free slots right now.
        <a href="<%= request.getContextPath() %>/doctors">Choose another doctor</a></p>
    <% } else { %>
    <%
        for (Object entryObj : slotsByDate.entrySet()) {
            Map.Entry day = (Map.Entry) entryObj;
            String dayKey = day.getKey() != null ? day.getKey().toString() : "";
            List daySlots = day.getValue() instanceof List ? (List) day.getValue() : null;
    %>
    <!-- Daily slots group -->
    <section class="day" style="margin-bottom: 20px;">
        <h2 style="text-align: left; font-size: 18px; margin-bottom: 10px;"><%= Html.esc(Html.friendlyDate(dayKey)) %></h2>
        <ul class="times" style="list-style: none; display: flex; flex-wrap: wrap; gap: 10px;">
            <%
                if (daySlots != null) {
                    for (Object slotObj : daySlots) {
                        Map s = (Map) slotObj;
                        String slotIdVal = s.get("slot_id") != null ? s.get("slot_id").toString() : "";
                        String startTimeVal = s.get("start_time") != null ? s.get("start_time").toString() : "";
            %>
            <!-- Individual slot link leading to booking form -->
            <li><a class="time btn btn-sm" href="<%= request.getContextPath() %><%= bookPath %>?doctor_id=<%= request.getAttribute("doctorId") %>&amp;slot_id=<%= Html.esc(slotIdVal) %>"><%= Html.esc(startTimeVal) %></a></li>
            <%
                    }
                }
            %>
        </ul>
    </section>
    <%
        }
    %>
    <% } %>
</div>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>