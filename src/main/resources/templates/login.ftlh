<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>

<@layout.page titleKey="login.title" menu=false>
    <#if failed>
        <p class="error" role="alert"><@spring.message "login.failed"/></p>
    </#if>
    <#if tooSoon>
        <p class="error" role="alert"><@spring.message "login.tooSoon"/></p>
    </#if>
    <#if loggedOut>
        <p role="status"><@spring.message "login.loggedOut"/></p>
    </#if>
    <form method="post" action="<@spring.url "/login"/>">
        <@layout.csrf/>
        <label for="username"><@spring.message "login.username"/></label>
        <input id="username" name="username" autocomplete="username" required autofocus>
        <label for="password"><@spring.message "login.password"/></label>
        <input id="password" name="password" type="password" autocomplete="current-password" required>
        <button type="submit"><@spring.message "login.submit"/></button>
    </form>
</@layout.page>
