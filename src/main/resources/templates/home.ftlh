<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>

<@layout.page titleKey="home.title">
    <p><@spring.message "home.loggedInAs"/> <strong>${username}</strong></p>
    <p><@spring.message "home.nothingYet"/></p>
    <form method="post" action="<@spring.url "/logout"/>">
        <@layout.csrf/>
        <button type="submit"><@spring.message "home.logout"/></button>
    </form>
</@layout.page>
