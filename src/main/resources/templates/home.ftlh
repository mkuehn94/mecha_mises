<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>

<@layout.page titleKey="home.title">
    <p><@spring.message "home.loggedInAs"/> <strong>${username}</strong></p>

    <p><a href="<@spring.url "/settings"/>"><@spring.message "settings.title"/></a></p>

    <section>
        <h2><@spring.message "x.title"/></h2>
        <#if xResult??>
            <p role="status"><@spring.message "x.result.${xResult}"/></p>
        </#if>
        <#if xUsername??>
            <p><@spring.message "x.connectedAs"/> <strong>@${xUsername}</strong></p>
            <form method="post" action="<@spring.url "/x/disconnect"/>">
                <@layout.csrf/>
                <button type="submit"><@spring.message "x.disconnect"/></button>
            </form>
        <#elseif xConfigured>
            <p><@spring.message "x.notConnected"/></p>
            <form method="post" action="<@spring.url "/x/connect"/>">
                <@layout.csrf/>
                <button type="submit"><@spring.message "x.connect"/></button>
            </form>
        <#else>
            <p><@spring.message "x.notConfigured"/></p>
        </#if>
    </section>

    <form method="post" action="<@spring.url "/logout"/>">
        <@layout.csrf/>
        <button type="submit"><@spring.message "home.logout"/></button>
    </form>
</@layout.page>
