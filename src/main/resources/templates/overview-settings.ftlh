<#if (RequestParameters.overview!"") == "saved"><p role="status"><@spring.message "settings.saved"/></p></#if>
<#if (RequestParameters.overview!"") == "stale"><p role="alert" class="error"><@spring.message "overview.stale"/></p></#if>
<details>
    <summary><@spring.message "overview.settings"/></summary>
    <p><@spring.message "overview.cleanup"/></p>
    <form method="post" class="filters" action="<@spring.url '/settings/overview'/>">
        <@layout.csrf/>
        <input type="hidden" name="account" value="${overviewPolicy.account()}">
        <input type="hidden" name="version" value="${overviewPolicy.version()?c}">
        <label><@spring.message "overview.refresh"/>
            <input type="number" min="2" max="300" required name="refreshSeconds" value="${overviewPolicy.refreshSeconds()?c}"></label>
        <label><@spring.message "overview.rows"/>
            <input type="number" min="1" max="200" required name="pageSize" value="${overviewPolicy.pageSize()?c}"></label>
        <label><@spring.message "overview.days"/>
            <input type="number" min="0" max="3650" required name="retentionDays" value="${overviewPolicy.retentionDays()?c}"></label>
        <button type="submit"><@spring.message "settings.save"/></button>
    </form>
</details>
