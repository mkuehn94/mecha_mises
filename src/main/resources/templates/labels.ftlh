<#-- Preserve escaped diagnostics and codes from earlier versions when no label exists. -->
<#macro label group code>${springMacroRequestContext.getMessage(group + "." + code?string, code?string)}</#macro>
<#macro reason text><#list text?split(" · ") as part><@label "ignored" part/><#sep> · </#sep></#list></#macro>
