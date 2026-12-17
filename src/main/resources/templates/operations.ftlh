<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>
<@layout.page titleKey="operations.title">
<#assign de=.locale?starts_with("de")>
<form method="post" action="<@spring.url '/operations'/>">
<@layout.csrf/>
<input type="hidden" name="account" value="${policy.account()}">
<input type="hidden" name="version" value="${policy.version()?c}">
<section>
<#list ["polling","stopped","automatic"] as name>
<label><@spring.message "operations.${name}"/> <select name="${name}"><option value="false" <#if !policy[name]()>selected</#if>>${de?then("Aus","Off")}</option><option value="true" <#if policy[name]()>selected</#if> <#if name=="automatic" && !policy.account()?has_content>disabled</#if>>${de?then("An","On")}</option></select></label>
</#list>
<p><@spring.message "operations.warning"/></p>
</section>
<section>
<#list ["intervalSeconds","maxPauseSeconds","pageSize","pagesPerRound","maxAgeHours","checkPages"] as name>
<label><@spring.message "operations.${name}"/> <input type="number" name="${name}" min="1" value="${policy[name]()?c}" required></label>
</#list>
</section>
<button class="primary">${de?then("Speichern","Save")}</button>
</form>
</@layout.page>
