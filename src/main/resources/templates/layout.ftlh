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
    <strong class="brand"><svg aria-hidden="true" viewBox="0 0 40 36" width="38" height="34" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><path d="M10 19Q20 5 30 19L28 26H12Z M12 22 5 19 3 12 M28 22 35 19 37 12 M10 23 5 25 3 29 M30 23 35 25 37 29 M14 26 10 29 9 33 M26 26 30 29 31 33 M3 12Q0 6 6 3L6 8 11 6Q10 14 3 12 M37 12Q40 6 34 3L34 8 29 6Q30 14 37 12"/><path d="M16 20h1m6 0h1" stroke="var(--accent)" stroke-width="3.5"/></svg><span>Mecha <b>Mises</b></span></strong>
        <#include "navigation.ftlh">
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
            <button type="submit"><svg aria-hidden="true" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round" stroke-linecap="round"><path d="M11 3H4v18h7M9 12h12m-5-5 5 5-5 5"/></svg> <@spring.message "home.logout"/></button>
        </form>
</header>
<#else>
    <img class="login-art" src="<@spring.url "/mises.webp"/>" alt="" fetchpriority="high">
</#if>
<main>
    <#if menu>
        <#local art="terminal">
        <#if ["wikis.title","persona.title","models.title","cases.title","drafts.title","chat.title"]?seq_contains(titleKey)><#local art="book"></#if>
        <#if ["keys.title","provider.title","spending.title","settings.title"]?seq_contains(titleKey)><#local art="key"></#if>
        <div class="page-title ${art}">
            <h1><@spring.message titleKey/></h1>
        </div>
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
