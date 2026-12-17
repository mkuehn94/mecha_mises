<#import "labels.ftlh" as labels>
<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>

<@layout.page titleKey="drafts.title">
    <#if result??>
        <p role="status" class="notice <#if !["posted", "denied", "edited"]?seq_contains(result)>error</#if>">
            <#if result == "edited">${(.lang=="de")?then("Entwurf gespeichert.","Draft saved.")}
            <#elseif result == "invalid">${(.lang=="de")?then("Ungültige Antwort.","Invalid reply.")}
            <#else><@spring.message "drafts.result.${result}"/></#if> <#if detail??>${detail}</#if>
        </p>
    </#if>
    <#assign de=.lang == "de">
    <p><a href="<@spring.url '/failed'/>"><@spring.message "failed.title"/></a></p>
    <#if generated??><p role="status" class="notice">${de?then("Entwurf erstellt. Bitte vor dem Versand prüfen.","Draft generated. Review it before publishing.")}</p></#if>
    <#if blocked??><p role="alert" class="notice error">${de?then("Neugenerierung nicht möglich","Cannot regenerate")} · ${blocked}</p></#if>
    <#if checkPolicy??><#include "reconciliation.ftlh"></#if>
    <#list drafts as draft>
        <article>
            <@layout.mention draft.mention()/>
            <p class="label"><@spring.message "drafts.reply"/> · ${draft.writtenAt()}</p>
            <p class="reply">${draft.text()}</p>
            <#if draft.revisions()?has_content>
                <details>
                    <summary>${de?then("Versionen vergleichen","Compare versions")} · ${draft.version()+1}</summary>
                    <table>
                        <thead><tr><th>Version</th><th>${de?then("Antwort","Reply")}</th></tr></thead>
                        <tbody>
                        <#list draft.revisions() as edit>
                            <tr><th scope="row">v${edit?index} · ${de?then("Ersetzt durch","Replaced by")} ${edit.editor().name()} · ${edit.at()}</th><td>${edit.previous().value()}</td></tr>
                        </#list>
                            <tr><th scope="row">v${draft.version()} · ${de?then("Aktuell","Current")}</th><td>${draft.text()}</td></tr>
                        </tbody>
                    </table>
                </details>
            </#if>
            <#if draft.status() == "pending">
                <form method="post" action="<@spring.url "/drafts/${draft.id()}/regenerate"/>">
                    <@layout.csrf/>
                    <input type="hidden" name="version" value="${draft.version()?c}">
                    <button type="submit">${de?then("Neu generieren","Regenerate")}</button>
                    <small>${de?then("Modellkosten möglich. Die aktuelle Version bleibt im Verlauf.", "Model costs may apply. The current version stays in history.")}</small>
                </form>
                <details>
                    <summary>${de?then("Bearbeiten","Edit")}</summary>
                    <form method="post" action="<@spring.url "/drafts/${draft.id()}/edit"/>">
                        <@layout.csrf/>
                        <input type="hidden" name="version" value="${draft.version()?c}">
                        <textarea aria-label="${de?then("Antwort","Reply")}" name="text" rows="4" required>${draft.text()}</textarea>
                        <button type="submit">${de?then("Entwurf speichern","Save draft")}</button>
                    </form>
                </details>
            </#if>
            <#if draft.sources()?has_content>
                <details>
                    <summary><@spring.message "drafts.sources"/> (${draft.sources()?size})</summary>
                    <#list draft.sources() as source>
                        <h3>${source.title()}</h3>
                        <p class="passage">${source.passage()}</p>
                    </#list>
                </details>
            </#if>
            <#if draft.status() == "approved">
                <#list pendingChecks![] as check>
                    <#if check.draftId() == draft.id()>
                        <p>${de?then("Automatische Prüfungen","Automatic checks")} ${check.attempts()} / ${checkPolicy.maxAttempts()} · <@labels.label "check" check.status()/>
                            <#if check.lastCheck()??> · ${check.lastCheck()?string}</#if>
                            <#if check.paging()> · ${de?then("Weitere Seiten offen","More pages pending")}</#if>
                        </p>
                    </#if>
                </#list>
                <form method="post" action="<@spring.url "/drafts/${draft.id()}/check"/>">
                    <@layout.csrf/>
                    <button type="submit">${de?then("Veröffentlichung prüfen","Check publication")}</button>
                </form>
                <p class="error"><@spring.message "drafts.notPostedYet"/> ${draft.reviewedBy()}</p>
            </#if>
            <div class="actions">
                <form method="post" action="<@spring.url "/drafts/${draft.id()}/post"/>">
                    <@layout.csrf/>
                    <input type="hidden" name="version" value="${draft.version()?c}">
                    <input type="hidden" name="requestId" value="${requestId}">
                    <input type="hidden" name="retry" value="${(draft.status() == 'approved')?c}">
                    <button type="submit" class="primary"><@spring.message (draft.status() == "approved")?then("drafts.tryAgain", "drafts.post")/></button>
                </form>
                <form method="post" action="<@spring.url "/drafts/${draft.id()}/deny"/>">
                    <@layout.csrf/>
                    <input type="hidden" name="version" value="${draft.version()?c}">
                    <button type="submit"><@spring.message "drafts.deny"/></button>
                </form>
            </div>
        </article>
    <#else>
        <p><@spring.message "drafts.none"/></p>
    </#list>
</@layout.page>
