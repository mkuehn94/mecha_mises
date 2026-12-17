<#import "/spring.ftl" as spring>

<#-- The frame around every page. Pages behind the login show the menu. -->
<#macro page titleKey menu=true>
<!DOCTYPE html>
<html lang="<@spring.message "language"/>" data-theme="${adminTheme!"system"}">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><@spring.message titleKey/> · Mecha Mises</title>
    <link rel="stylesheet" href="<@spring.url "/style.css"/>">
</head>
<body class="<#if menu>admin<#else>signin</#if>">
<#if menu>
<header>
    <strong class="brand"><svg aria-hidden="true" viewBox="0 0 36 36" width="32" height="32"><rect width="36" height="36" rx="9" fill="currentColor"/><path d="M7 25V11l6 8 5-8 5 8 6-8v14" fill="none" stroke="var(--card)" stroke-width="3" stroke-linejoin="round"/></svg> Mecha Mises</strong>
        <nav>
            <#list ["home.title:/", "queues.title:/queues", "alerts.title:/alerts", "cases.title:/cases", "drafts.title:/drafts", "finished.title:/drafts/finished", "ignored.title:/ignored", "persona.title:/persona", "chat.title:/chat", "models.title:/models", "wikis.title:/wikis", "keys.title:/keys", "settings.title:/settings"] as entry>
                <#assign parts = entry?split(":")>
                <a href="<@spring.url parts[1]/>"<#if parts[0] == titleKey> aria-current="page"</#if>><@spring.message parts[0]/></a>
            </#list>
        </nav>
        <form class="themes" method="post" action="<@spring.url "/theme"/>" aria-label="<@spring.message "theme.title"/>">
            <small role="alert" hidden><@spring.message "theme.failed"/></small>
            <@csrf/>
            <#list ["system","day","night"] as mode>
                <button name="theme" value="${mode}" aria-pressed="${((adminTheme!"system")==mode)?c}"><@spring.message "theme.${mode}"/></button>
            </#list>
        </form>
        <script defer src="<@spring.url "/theme.js"/>"></script>
        <form method="post" action="<@spring.url "/logout"/>">
            <@csrf/>
            <button type="submit"><@spring.message "home.logout"/></button>
        </form>
</header>
<#else>
    <img class="login-art" src="<@spring.url "/mises.webp"/>" alt="" fetchpriority="high">
</#if>
<main>
    <#if menu>
        <h1><@spring.message titleKey/></h1>
    <#else>
        <p class="login-mark">MoltRepublic <span>/</span> Admin</p>
        <h1>Mecha <span>Mises</span></h1>
    </#if>
    <#nested>
</main>
</body>
</html>
</#macro>

<#-- Proves that a form was sent from our own page. Every form that posts needs it. -->
<#macro csrf>
<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
</#macro>

<#-- A mention with the post it replies to, and a link to it on X. -->
<#macro mention post>
<#if post.parent()??>
    <p class="label"><@spring.message "post.parent"/></p>
    <blockquote class="parent">${post.parent()}</blockquote>
</#if>
<p class="label"><@spring.message "post.mention"/> · <@postLink post.id()/></p>
<blockquote>${post.text()}</blockquote>
</#macro>

<#macro postLink id>
<a href="https://x.com/i/web/status/${id}" target="_blank" rel="noopener noreferrer"><@spring.message "post.open"/></a>
</#macro>
