<#import "notices.ftlh" as notices>
<#import "charts.ftlh" as c>
<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>

<#import "activity.ftlh" as a>

<@layout.page titleKey="home.title">
    <div class="actions">
        <a href="<@spring.url '/operations'/>"><@spring.message "operations.title"/> · <@spring.message (policy.automatic())?then("operations.automatic","operations.manual")/></a>
        <#if policy.stopped()><strong class="error"><@spring.message "operations.stopped"/></strong>
        <#else><form method="post" action="<@spring.url '/operations/stop'/>"><@layout.csrf/><button type="submit"><@spring.message "operations.stopped"/></button></form></#if>
    </div>
    <p><@spring.message "home.loggedInAs"/> <strong>${username}</strong></p>

    <#include "overview-settings.ftlh">
    <div data-live data-refresh="${overviewPolicy.refreshSeconds()?c}">
        <p class="note"><a href="<@spring.url '/operations'/>">Polling · <@spring.message "schedule.${schedule.state()}"/></a>
        <#if schedule.nextAt()??> · <@spring.message "schedule.next"/> <@a.time schedule.nextAt()/></#if></p>
        <@a.refresh/>
        <@notices.active incidents/>
        <@a.cards/>
        <section>
            <h2><@spring.message "queue.last"/></h2>
            <#if snapshot.polls()?has_content><@a.poll snapshot.polls()?first/><#else><@spring.message "queue.empty"/></#if>
            <#list working as row><@a.entry row/></#list>
        </section>
    </div>
    <@c.charts/>
    <div class="dashboard">
    <section>
        <h2><@spring.message "x.title"/></h2>
        <#if xResult??>
            <p role="status"><@spring.message "x.result.${xResult}"/></p>
        </#if>
        <#if xUsername??>
            <p><@spring.message "x.connectedAs"/> <strong>@${xUsername}</strong></p>
            <form method="post" action="<@spring.url "/x/disconnect"/>">
                <@layout.csrf/>
                <button type="submit"><@spring.message "x.disconnect"/></button>
            </form>
        <#elseif xConfigured>
            <p><@spring.message "x.notConnected"/></p>
            <form method="post" action="<@spring.url "/x/connect"/>">
                <@layout.csrf/>
                <button type="submit"><@spring.message "x.connect"/></button>
            </form>
        <#else>
            <p><@spring.message "x.notConfigured"/></p>
        </#if>
    </section>

    <section>
        <h2><@spring.message "limits.title"/></h2>
        <table>
            <#list limits as limit>
                <tr>
                    <th scope="row"><@spring.message "limits.${limit.name()}"/></th>
                    <td>${limit.value()}</td>
                    <td class="note"><#if limit.resetsAt()??><@spring.message "limits.resetsAt"/> ${limit.resetsAt()}</#if></td>
                </tr>
            </#list>
        </table>
    </section>

    <section>
        <h2><@spring.message "costs.title"/></h2>
        <table>
            <#list costs as cost>
                <tr>
                    <th scope="row"><@spring.message "costs.${cost.name()}"/></th>
                    <td>${cost.value()}</td>
                </tr>
            </#list>
        </table>
    </section>
    </div>
</@layout.page>
