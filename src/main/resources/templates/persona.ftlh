<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>

<@layout.page titleKey="persona.title">
    <#if saved??>
        <p role="status"><@spring.message "persona.saved"/></p>
    </#if>
    <form method="post" action="<@spring.url "/persona"/>">
        <@layout.csrf/>
        <#list fields as field>
            <h2><label for="${field.name()}"><@spring.message "persona.${field.name()}"/></label></h2>
            <p id="${field.name()}-about" class="note"><@spring.message "persona.${field.name()}.about"/></p>
            <#if !field.valid()>
                <p class="error" role="alert">
                    <@spring.messageArgs "persona.unusable", [field.mostCharacters()] />
                </p>
            </#if>
            <textarea id="${field.name()}" name="${field.name()}" rows="16" required
                      maxlength="${field.mostCharacters()?c}" aria-describedby="${field.name()}-about">
${field.text()}</textarea>
            <#if field.lastChange()??>
                <p class="note"><@spring.message "settings.lastChange"/> ${field.lastChange()}</p>
            </#if>
            <#if field.original()??>
                <details>
                    <summary><@spring.message "persona.original"/></summary>
                    <p class="passage">${field.original()}</p>
                </details>
            </#if>
        </#list>
        <button type="submit" class="primary"><@spring.message "settings.save"/></button>
    </form>
</@layout.page>
