<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>

<@layout.page titleKey="drafts.title">
    <#if result??>
        <p role="status" class="notice <#if !["posted", "denied"]?seq_contains(result)>error</#if>">
            <@spring.message "drafts.result.${result}"/> <#if detail??>${detail}</#if>
        </p>
    </#if>
    <#list drafts as draft>
        <article>
            <@layout.mention draft.mention()/>
            <p class="label"><@spring.message "drafts.reply"/> · ${draft.writtenAt()}</p>
            <p class="reply">${draft.text()}</p>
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
                <p class="error"><@spring.message "drafts.notPostedYet"/> ${draft.reviewedBy()}</p>
            </#if>
            <div class="actions">
                <form method="post" action="<@spring.url "/drafts/${draft.id()}/post"/>">
                    <@layout.csrf/>
                    <button type="submit" class="primary"><@spring.message (draft.status() == "approved")?then("drafts.tryAgain", "drafts.post")/></button>
                </form>
                <form method="post" action="<@spring.url "/drafts/${draft.id()}/deny"/>">
                    <@layout.csrf/>
                    <button type="submit"><@spring.message "drafts.deny"/></button>
                </form>
            </div>
        </article>
    <#else>
        <p><@spring.message "drafts.none"/></p>
    </#list>
</@layout.page>
