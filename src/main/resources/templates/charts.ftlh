<#import "/spring.ftl" as spring>
<#import "activity.ftlh" as a>
<#macro query><#if period.start()??>start=${period.start()}&amp;end=${period.end()}<#else>days=${(period.days()!1)?c}</#if></#macro>

<#macro graph name expanded=false>
<#local chart=dashboard.charts()[name]>
<#local series=chart.values()>
<#local peak=dashboard.scale(name)>
<#local size=series?values?first?size>
<#local width=300/size>
<#local unit=chart.unit()>
<h2><@spring.message "chart.${name}"/> · <@spring.message "chart.${unit}"/></h2>
<svg viewBox="0 0 300 90" role="img" aria-label="<@spring.message "chart.${name}"/>" class="plot">
    <path d="M0 4H300 M0 44H300 M0 84H300" stroke="var(--line)" stroke-width=".7" fill="none"/>
    <#list series as label, points>
        <#local color="var(--series"+label?index+")">
        <#list 0..<size as i>
            <#if points[i]??>
                <#local x=width*(i+0.5)>
                <#local y=84-80*points[i]/peak>
                <#if i gt 0 && points[i-1]??>
                    <line x1="${(x-width)?c}" y1="${(84-80*points[i-1]/peak)?c}" x2="${x?c}" y2="${y?c}" stroke="${color}" stroke-width="1.5"/>
                </#if>
                <circle cx="${x?c}" cy="${y?c}" r="1.7" fill="${color}"><title><@spring.message "chart.${label}"/> · ${points[i]?c}</title></circle>
            </#if>
        </#list>
    </#list>
    <#if expanded>
    <#list 0..<size as i>
        <#local start=dashboard.range().from()+dashboard.range().width()*i>
        <a href="<@spring.url "/queues"/>?from=${start?c}&amp;until=${[start+dashboard.range().width(),dashboard.range().until()]?min?c}">
            <rect x="${(width*i)?c}" width="${width?c}" height="90" fill="transparent"><title><@a.time start/></title></rect>
        </a>
    </#list>
    </#if>
</svg>
<div class="legend">
<#list series as label, points>
    <small style="--key:var(--series${label?index})"><@spring.message "chart.${label}"/> <b><#if points[size-1]??>${points[size-1]?string["0.#########"]}<#else>—</#if></b></small>
</#list>
</div>
<#if expanded>
<div class="chart-table">
<table>
<thead><tr><th>UTC</th><#list series?keys as label><th><@spring.message "chart.${label}"/></th></#list></tr></thead>
<tbody>
<#list 0..<size as i>
    <#local start=dashboard.range().from()+dashboard.range().width()*i>
    <tr>
        <th><a href="<@spring.url "/queues"/>?from=${start?c}&amp;until=${[start+dashboard.range().width(),dashboard.range().until()]?min?c}"><@a.time start/></a></th>
        <#list series as label,points><td><#if points[i]??>${points[i]?c}<#else>—</#if></td></#list>
    </tr>
</#list>
</tbody>
</table>
</div>
</#if>
</#macro>

<#macro charts>
<div class="toolbar">
    <h2><@spring.message "chart.title"/></h2>
    <div class="actions">
        <#list [1,7,30] as days>
        <a class="button" href="?days=${days}"><@spring.message "chart.days${days}"/></a>
        </#list>
    </div>
</div>
<form class="filters" method="get">
    <label><@spring.message "chart.start"/><input type="date" name="start" value="${period.start()!}" required></label>
    <label><@spring.message "chart.end"/><input type="date" name="end" value="${period.end()!}" required></label>
    <button type="submit"><@spring.message "queue.apply"/></button>
    <small><@a.time dashboard.range().from()/> – <@a.time dashboard.range().until()/></small>
</form>
<p class="note"><@spring.message "chart.legend"/></p>
<div class="graphs">
<#list dashboard.charts()?keys as name>
    <a class="visual" href="<@spring.url "/stats/"/>${name}?<@query/>"><@graph name/></a>
</#list>
</div>
<dialog id="chart-detail">
    <form method="dialog"><button><@spring.message "chart.close"/></button></form>
    <div class="expanded"></div>
</dialog>
<script defer src="<@spring.url "/charts.js"/>"></script>
</#macro>
