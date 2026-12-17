<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>
<#import "activity.ftlh" as a>
<#assign de=.lang=="de">
<@layout.page titleKey="audit.title">
<p class="note">${de?then("Schreibzugriffe aus UI und REST. HTTP-Status und fachliches Ergebnis können voneinander abweichen.","Writes from the UI and REST. HTTP status and business outcome can differ.")}</p>
<section>
<#list actions as item>
    <div class="entry">
        <small><@a.time item.started()/> · ${item.actor()}</small>
        <code>${item.method()} ${item.route()}</code>
        <b>${(item.status()?c)!"—"}</b>
    </div>
<#else><@spring.message "queue.empty"/></#list>
</section>
<div class="toolbar">
<#if page gt 1><a href="?page=${(page-1)?c}">← ${de?then("Zurück","Back")}</a></#if>
<#if actions?size==50><a href="?page=${(page+1)?c}">${de?then("Weiter","Next")} →</a></#if>
</div>
</@layout.page>
