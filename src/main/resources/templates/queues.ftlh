<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>
<#import "activity.ftlh" as a>
<#macro pageLink number label>
<a class="button" href="?queue=${(filter.queue()!'')?url('UTF-8')}&amp;author=${(filter.author()!'')?url('UTF-8')}&amp;page=${number?c}<#if filter.poll()??>&amp;poll=${filter.poll()?c}</#if><#if filter.from()??>&amp;from=${filter.from()?c}</#if><#if filter.until()??>&amp;until=${filter.until()?c}</#if>"><@spring.message label/></a>
</#macro>
<@layout.page titleKey="queues.title">
<form method="get" class="filters">
<label><@spring.message "queue.status"/>
<select name="queue"><option value=""><@spring.message "queue.all"/></option>
<#list a.queues as queue><option value="${queue}" <#if (filter.queue()!"")==queue>selected</#if>><@spring.message "queue.${queue}"/></option></#list>
</select></label>
<label><@spring.message "queue.author"/><input name="author" value="${filter.author()!}"></label>
<label>Poll ID<input name="poll" type="number" value="<#if filter.poll()??>${filter.poll()?c}</#if>"></label>
<#if filter.from()??><input type="hidden" name="from" value="${filter.from()?c}"></#if>
<#if filter.until()??><input type="hidden" name="until" value="${filter.until()?c}"></#if>
<button type="submit"><@spring.message "queue.apply"/></button>
<a href="<@spring.url "/queues"/>"><@spring.message "queue.reset"/></a>
</form>
<div data-live data-refresh="${overviewPolicy.refreshSeconds()?c}">
    <@a.refresh/>
    <#if filter.from()??><@a.time filter.from()/></#if> <#if filter.until()??> – <@a.time filter.until()/></#if>
    <@a.cards/>
    <section>
        <#list page.entries() as row><@a.entry row/><#else><@spring.message "queue.empty"/></#list>
        <div class="actions">
            <#assign index=filter.page()!0>
            <#if index gt 0><@pageLink index-1 "queue.previous"/></#if>
            <#if page.more()><@pageLink index+1 "queue.next"/></#if>
        </div>
    </section>
    <section>
        <h2><@spring.message "queue.polls"/></h2>
        <#list snapshot.polls() as run><@a.poll run/><#else><@spring.message "queue.empty"/></#list>
    </section>
</div>
</@layout.page>
