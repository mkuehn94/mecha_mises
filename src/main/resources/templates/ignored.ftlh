<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>

<@layout.page titleKey="ignored.title">
    <p><a href="<@spring.url '/failed'/>"><@spring.message "failed.title"/></a></p>
    <#list mentions as ignored>
        <article>
            <p><strong><@spring.message "ignored.${ignored.reason()}"/></strong> · ${ignored.at()}</p>
            <p class="note">${ignored.detail()}</p>
            <@layout.mention ignored.mention()/>
        </article>
    <#else>
        <p><@spring.message "ignored.none"/></p>
    </#list>
</@layout.page>
