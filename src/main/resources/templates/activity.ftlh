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
<#macro cards>
<div class="tiles">
<#list openQueues as queue>
    <a class="tile" href="<@spring.url "/queues"/>?queue=${queue}">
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
    <p class="note">${run.pages()} <@spring.message "queue.pages"/> · ${run.fetched()} <@spring.message "queue.fetched"/> · ${run.inserted()} <@spring.message "queue.inserted"/> · ${run.fetched()-run.inserted()} <@spring.message "queue.duplicates"/></p>
    <#if run.error()??><p class="error">${run.error()}</p></#if>
</#macro>
<#macro entry row>
<a class="entry" href="<@spring.url "/queues/"/>${row.id()?url("UTF-8")}">
    <small>#${row.id()} · <@spring.message "queue.author"/> ${row.author()} · <@time row.received()/></small>
    <span>${row.text()}</span>
    <b><@spring.message "queue.${row.queue()}"/><#if row.step()??> · ${row.step()}</#if></b>
</a>
</#macro>
