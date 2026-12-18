<#import "labels.ftlh" as labels>
<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>
<#assign de=.lang=="de">
<@layout.page titleKey="chat.title">
    <p class="notice">${de?then("Nur Simulation. Keine Verbindung zu X. Modell- und Wiki-Aufrufe sind echt und können Kosten verursachen.", "Simulation only. No X connection. Model and wiki calls are real and may incur costs.")}</p>
    <form method="post" action="<@spring.url '/chat'/>">
        <@layout.csrf/>
        <label><input type="checkbox" name="automatic" value="true"> ${de?then("Automatisch im Chat antworten", "Reply automatically in chat")}</label>
        <button type="submit">${de?then("Neue Unterhaltung", "New conversation")}</button>
    </form>
    <#if chat??>
        <form method="get" action="<@spring.url '/chat'/>">
            <label>${de?then("Verlauf","History")}
                <select name="id">
                    <#list chats as item>
                        <option value="${item.id()}" <#if item.id()==chat.id()>selected</#if>>${item.created()} · ${item.automatic()?then("Auto", de?then("Prüfung", "Review"))}</option>
                    </#list>
                </select>
            </label>
            <button type="submit">${de?then("Öffnen / Aktualisieren","Open / Refresh")}</button>
        </form>
        <#list messages as msg>
            <article id="${msg.id()}">
                <small><@labels.label "chat" msg.language()/> · <@labels.label "chat" msg.status()/></small>
                <#if msg.parent()??><a href="#${msg.parent()}">↩ ${de?then("Bezug", "Parent")}</a></#if>
                <blockquote>${msg.question()}</blockquote>
                <#if msg.reason()??><p role="status"><@labels.reason msg.reason()/></p></#if>
                <#if msg.status()=="answered">
                    <p class="reply"><strong>@mecha_mises</strong> ${msg.answer()}</p>
                <#elseif msg.status()=="pending" || msg.status()=="review">
                    <#if msg.status()=="review">
                        <form method="post" action="<@spring.url '/chat/'+chat.id()+'/'+msg.id()+'/review'/>">
                            <@layout.csrf/>
                            <button type="submit">${de?then("Vom Prüfmodell bewerten lassen", "Ask the review model")}</button>
                        </form>
                    </#if>
                    <form method="post" action="<@spring.url '/chat/'+chat.id()+'/'+msg.id()+'/decide'/>">
                        <@layout.csrf/>
                        <label>${de?then("Antwort prüfen", "Review reply")}
                            <textarea name="text" rows="4" required>${(msg.answer())!""}</textarea>
                        </label>
                        <button class="primary" type="submit" name="deny" value="false">${de?then("Im Testchat antworten","Reply in test chat")}</button>
                        <button type="submit" name="deny" value="true" formnovalidate>${de?then("Ablehnen","Deny")}</button>
                    </form>
                </#if>
                <details>
                    <summary>${de?then("Schritte, Quellen und Kosten","Steps, sources and costs")}</summary>
                    <ol>
                        <#list msg.steps() as step><li><@labels.label "step" step.name()/> · <@labels.label "queue" step.status()/> <#if step.duration()??>· ${step.duration()} ms</#if></li></#list>
                    </ol>
                    <#list msg.searches() as search><p>${search.protocol()} · <@labels.wikiOperation search.protocol() search.tool()/> · ${search.argument()} · <@labels.label "wiki" search.status()/></p></#list>
                    <#list msg.sources() as source><h3>${source.title()}</h3><p class="passage">${source.passage()}</p></#list>
                    <#list msg.charges() as charge><p><@labels.label "costs" charge.task()/> · ${(charge.model())!"—"} · ${charge.usd()?c} USD</p></#list>
                </details>
            </article>
        </#list>
        <form method="post" action="<@spring.url '/chat/'+chat.id()+'/ask'/>">
            <@layout.csrf/>
            <label>${de?then("Frage an @mecha_mises", "Ask @mecha_mises")}
                <textarea rows="3" name="text" maxlength="25000" required></textarea>
            </label>
            <label>${de?then("Sprache","Language")}
                <select name="language">
                    <option value="">Auto</option><option value="GERMAN">Deutsch</option><option value="ENGLISH">English</option>
                </select>
            </label>
            <label>${de?then("Antwort auf","In reply to")}
                <select name="parent">
                    <option value="">${de?then("Neues Thema","New topic")}</option>
                    <#assign answered=messages?filter(m -> m.status()=="answered")>
                    <#list answered as msg>
                        <option value="${msg.id()}" <#if msg?is_last>selected</#if>>${msg.answer()?truncate(72)}</option>
                    </#list>
                </select>
            </label>
            <button type="submit" class="primary">${de?then("Testen", "Send test")}</button>
        </form>
    </#if>
</@layout.page>
