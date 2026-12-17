<#import "labels.ftlh" as labels>
<#import "/spring.ftl" as spring>
<#assign openQueues=["inbox","working","retry","cases","review","sending","uncertain"]>
<#assign queues=openQueues+["ignored","denied","expired","posted"]>
<#macro time stamp>${stamp?number_to_datetime?string("iso s u")?replace("T"," ")?replace("Z"," UTC")}</#macro>
<#macro age stamp>${[((now-stamp)/60000)?floor,0]?max?c} min</#macro>
<#macro refresh>
<div class="toolbar">
    <small><@spring.message "queue.updated"/> <@time now/></small>
    <a class="button" href=""><@spring.message "queue.refresh"/></a>
    <small class="error" hidden data-disconnected><@spring.message "queue.disconnected"/></small>
</div>
<script src="<@spring.url "/live.js"/>" defer></script>
</#macro>
<#assign icons={
"inbox":"M6 4h12l4 10v6H2v-6zM2 14h6l2 3h4l2-3h6",
"working":"M13 2 4 14h7l-1 8 10-12h-8z",
"retry":"M3 5v6h6M3 11a9 9 0 1 1 2 7",
"cases":"M12 3 2 21h20zM12 10v4m0 3v.2",
"review":"M9 5H4v16h16v-8M10 14v-3l9-9 3 3-9 9z",
"sending":"M2 10 22 2l-8 20-3-9zM11 13 22 2",
"uncertain":"M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0M9 9a3 3 0 1 1 4 3l-1 2M12 17v.1"}>
<#macro cards>
<div class="tiles">
<#list openQueues as queue>
    <a class="tile" href="<@spring.url "/queues"/>?queue=${queue}">
        <svg aria-hidden="true" viewBox="0 0 24 24" width="19" height="19" stroke="currentColor" fill="none" stroke-width="1.8" stroke-linejoin="round" stroke-linecap="round"><path d="${icons[queue]}"/></svg>
        <span><@spring.message "queue.${queue}"/></span>
        <#list snapshot.queues()?filter(q -> q.queue()==queue) as count>
            <strong>${count.total()}</strong>
            <small><@age count.oldest()/></small>
        <#else>
            <strong>0</strong>
        </#list>
    </a>
</#list>
</div>
</#macro>
<#macro poll run>
    <a href="<@spring.url "/queues"/>?poll=${run.id()?c}">Poll #${run.id()?c}</a>
    · <@time run.started()/>
    · <#if run.finished()??>${(run.finished()-run.started())?c} ms<#else><@spring.message "queue.running"/></#if>
    <p class="note">${run.pages()} <@spring.message "queue.pages"/> · ${run.fetched()} <@spring.message "queue.fetched"/> · ${run.inserted()} <@spring.message "queue.inserted"/> · ${run.fetched()-run.inserted()} <@spring.message "queue.duplicates"/><#if run.usd()??> · ${run.usd()?c} USD</#if></p>
    <#if run.error()??><p class="error">${run.error()}</p></#if>
</#macro>
<#macro entry row>
<a class="entry" href="<@spring.url "/queues/"/>${row.id()?url("UTF-8")}">
    <small>#${row.id()} · <@spring.message "queue.author"/> ${row.author()} · <@time row.received()/></small>
    <span>${row.text()}</span>
    <b><@spring.message "queue.${row.queue()}"/><#if row.step()??> · <@labels.label "step" row.step()/></#if></b>
</a>
</#macro>
