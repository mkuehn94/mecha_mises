<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>
<#import "charts.ftlh" as c>
<@layout.page titleKey="chart.title">
<p><a href="<@spring.url "/"/>?<@c.query/>"><@spring.message "home.title"/></a></p>
<section class="stat"><@c.graph name true/></section>
</@layout.page>
