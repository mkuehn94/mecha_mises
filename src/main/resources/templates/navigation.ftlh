<#assign activePage=titleKey>
<#import "/spring.ftl" as spring>
<#macro link key path icon label=key>
<a href="<@spring.url path/>"<#if key == activePage> aria-current="page"</#if>>
    <svg aria-hidden="true" viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="${icon}"/></svg>
    <@spring.message label/>
</a>
</#macro>
<nav aria-label="<@spring.message 'nav.main'/>">
    <div>
        <h2><@spring.message "nav.monitor"/></h2>
        <@link "home.title" "/" "M3 3h7v7H3z M14 3h7v7h-7z M3 14h7v7H3z M14 14h7v7h-7z"/>
        <@link "queues.title" "/queues" "M4 5h1m4 0h11M4 12h1m4 0h11M4 19h1m4 0h11"/>
        <@link "alerts.title" "/alerts" "M5 10a7 7 0 0 1 14 0v4l2 3H3l2-3z M10 20q2 3 4 0"/>
    </div>
    <div>
        <h2><@spring.message "nav.ai"/></h2>
        <@link "provider.title" "/models/provider" "M8 3v5m8-5v5M5 8h14v3a7 7 0 0 1-14 0zM12 18v4"/>
        <@link "models.title" "/models" "M5 5h14v14H5z M9 9h6v6H9z M9 2v3m6-3v3M9 19v3m6-3v3M2 9h3m-3 6h3M19 9h3m-3 6h3" "nav.models"/>
        <@link "wikis.title" "/wikis" "M12 6Q7 3 2 5v14q5-2 10 1 5-3 10-1V5q-5-2-10 1v14" "nav.wikis"/>
        <@link "persona.title" "/persona" "M16 7a4 4 0 1 1-8 0 4 4 0 1 1 8 0M4 21a8 7 0 0 1 16 0"/>
        <@link "chat.title" "/chat" "M3 4h18v13H9l-6 4z M7 9h10M7 13h6"/>
    </div>
    <div>
        <h2><@spring.message "nav.responses"/></h2>
        <@link "drafts.title" "/drafts" "M14 5l5 5M3 21l5-1L21 7l-4-4L4 16z"/>
        <@link "cases.title" "/cases" "M12 3 2 21h20zM12 10v4m0 3v.2"/>
        <@link "finished.title" "/drafts/finished" "M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0M8 12l3 3 5-6"/>
        <@link "ignored.title" "/ignored" "M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0M6 6l12 12"/>
        <@link "failed.title" "/failed" "M6 3h12l4 5v8l-4 5H6l-4-5V8zM9 9l6 6m0-6-6 6" "nav.failed"/>
    </div>
    <div>
        <h2><@spring.message "nav.manage"/></h2>
        <@link "operations.title" "/operations" "M12 2v10M6 5a9 9 0 1 0 12 0"/>
        <@link "spending.title" "/settings/spending" "M3 5h16v15H3zM15 10h6v5h-6zM3 5l13-3v3" "nav.budget"/>
        <@link "keys.title" "/keys" "M13 11a5.5 5.5 0 1 1 3 3L9 21H3v-5l3-3h3z M17 7h.1" "nav.keys"/>
        <@link "audit.title" "/audit" "M5 3h14v18H5z M9 8h6M9 12h6M9 16h3"/>
        <@link "settings.title" "/settings" "M3 7h4m4 0h10M3 17h10m4 0h4M7 5h4v4H7zM13 15h4v4h-4z"/>
    </div>
</nav>
