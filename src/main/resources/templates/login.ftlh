<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>

<@layout.page titleKey="login.title" menu=false>
    <#if failed>
        <p class="error" role="alert"><#if secondFactor>${(.lang=="de")?then("Anmeldedaten oder Code ungültig.", "Invalid credentials or code.")}<#else><@spring.message "login.failed"/></#if></p>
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
        <#if secondFactor>
            <label for="code">${(.lang=="de")?then("Authenticator-Code","Authenticator code")}</label>
            <input id="code" name="code" inputmode="numeric" pattern="[0-9]{6}" maxlength="6" autocomplete="one-time-code" required>
        </#if>
        <button type="submit"><@spring.message "login.submit"/></button>
    </form>
</@layout.page>
