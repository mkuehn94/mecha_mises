-- The newest connection began at t=1000. Older rows cannot reliably be assigned.
INSERT INTO x_connection VALUES (1,'77','mecha_mises','test','test',10000,1000);
INSERT INTO mention VALUES
 ('1001','41','historical','ENGLISH',NULL,NULL,1,1,999),
 ('1002','42','current','ENGLISH',NULL,NULL,1,0,1000),
 ('1003','43','ignored','GERMAN',NULL,NULL,0,0,1001);
INSERT INTO draft(id, mention_id,text,written_at,status) VALUES
 ('496f9ae3-e581-4fdc-ad04-c723478119b0','1001','Earlier answer',999,'pending'),
 ('496f9ae3-e581-4fdc-ad04-c723478119b1','1002','Current answer',1000,'pending');
INSERT INTO draft_source VALUES
 ('496f9ae3-e581-4fdc-ad04-c723478119b0',0,'Earlier title','Earlier passage'),
 ('496f9ae3-e581-4fdc-ad04-c723478119b1',0,'First title','First passage'),
 ('496f9ae3-e581-4fdc-ad04-c723478119b1',1,'Second title','Second passage');
INSERT INTO ignored_mention VALUES ('1003','43','NOT_ADDRESSED','Implicit tag',1001);
INSERT INTO reply_prompt_change(name,text,changed_by,changed_at) VALUES ('PERSONA','Historic persona','admin',1000);
INSERT INTO expense(category,nano_usd,spent_at) VALUES ('REPLY',123456,999);
