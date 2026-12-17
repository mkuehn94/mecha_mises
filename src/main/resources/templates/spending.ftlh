<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>
<@layout.page titleKey="spending.title">
<#assign de=.locale?starts_with("de")>
<form method="post" action="<@spring.url '/settings/spending'/>">
<@layout.csrf/>
<input type="hidden" name="version" value="${plan.version()?c}">
<section>
<#list ["draftsPerHour","draftsPerDay","authorPerDay","cooldownSeconds","pending"] as name>
<label><@spring.message "spending.${name}"/> <input type="number" name="${name}" min="0" value="${plan[name]()?c}" required></label>
</#list>
</section>
<section>
<p><@spring.message "spending.note"/></p>
<#list ["inferenceBudget","xBudget","modelReserve","ownRead","otherPost","reply"] as name>
<label><@spring.message "spending.${name}"/> (USD) <input type="number" name="${name}" step="0.000000001" min="0" value="${plan[name]()?c}" required></label>
</#list>
</section>
<button class="primary">${de?then("Speichern","Save")}</button>
</form>
</@layout.page>
