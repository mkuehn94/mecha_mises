<#import "/spring.ftl" as spring>

<#-- The frame around every page. Pages behind the login show the menu. -->
<#macro page titleKey menu=true>
<!DOCTYPE html>
<html lang="<@spring.message "language"/>">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><@spring.message titleKey/> · Mecha Mises</title>
    <link rel="stylesheet" href="<@spring.url "/style.css"/>">
</head>
<body>
<header>
    <strong>Mecha Mises</strong>
    <#if menu>
        <nav>
            <#list ["home.title:/", "drafts.title:/drafts", "finished.title:/drafts/finished", "ignored.title:/ignored", "persona.title:/persona", "settings.title:/settings"] as entry>
                <#assign parts = entry?split(":")>
                <a href="<@spring.url parts[1]/>"<#if parts[0] == titleKey> aria-current="page"</#if>><@spring.message parts[0]/></a>
            </#list>
        </nav>
        <form method="post" action="<@spring.url "/logout"/>">
            <@csrf/>
            <button type="submit"><@spring.message "home.logout"/></button>
        </form>
    </#if>
</header>
<main>
    <h1><@spring.message titleKey/></h1>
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
