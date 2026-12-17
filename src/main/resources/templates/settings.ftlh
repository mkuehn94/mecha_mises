<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>

<@layout.page titleKey="settings.title">
    <p><a href="<@spring.url "/"/>"><@spring.message "home.title"/></a></p>
    <h2><@spring.message "settings.title"/></h2>
    <#if saved??>
        <p role="status"><@spring.message "settings.saved"/></p>
    </#if>
    <form method="post" action="<@spring.url "/settings"/>">
        <@layout.csrf/>
        <#list fields as field>
            <label for="${field.name()}"><@spring.message "settings.${field.name()}"/></label>
            <#if !field.valid()>
                <p class="error" role="alert">
                    <@spring.messageArgs "settings.outOfRange", [field.smallest()?c, field.largest()?c] />
                </p>
            </#if>
            <input id="${field.name()}" name="${field.name()}" type="number" required
                   min="${field.smallest()?c}" max="${field.largest()?c}" value="${field.value()}">
            <#if field.lastChange()??>
                <p class="note"><@spring.message "settings.lastChange"/> ${field.lastChange()}</p>
            </#if>
        </#list>
        <button type="submit"><@spring.message "settings.save"/></button>
    </form>
</@layout.page>
