-- DBUPDATE-035-0.SQL
-- Insert pre-configured route models for government document management

-- Insert "涉密文件定密流程" (Classified Document Classification Process)
-- Steps: 起草→审核→审批→定密
INSERT INTO T_ROUTE_MODEL (RTM_ID_C, RTM_NAME_C, RTM_STEPS_C, RTM_CREATEDATE_D) VALUES ('pre-config-classified', '涉密文件定密流程', '[{"name":"起草","type":"VALIDATE","target":{"type":"USER","name":"起草人"},"transitions":[{"name":"VALIDATED","actions":[]}]},{"name":"部门审核","type":"APPROVE","target":{"type":"GROUP","name":"部门负责人"},"transitions":[{"name":"APPROVED","actions":[]},{"name":"REJECTED","actions":[]}]},{"name":"保密办审批","type":"APPROVE","target":{"type":"GROUP","name":"保密办"},"transitions":[{"name":"APPROVED","actions":[]},{"name":"REJECTED","actions":[]}]},{"name":"定密","type":"VALIDATE","target":{"type":"USER","name":"定密责任人"},"transitions":[{"name":"VALIDATED","actions":[]}]}]', CURRENT_TIMESTAMP);

-- Insert "文件分送流程" (Document Distribution Process)
-- Steps: 拟稿→审核→签发→分送
INSERT INTO T_ROUTE_MODEL (RTM_ID_C, RTM_NAME_C, RTM_STEPS_C, RTM_CREATEDATE_D) VALUES ('pre-config-distribution', '文件分送流程', '[{"name":"拟稿","type":"VALIDATE","target":{"type":"USER","name":"拟稿人"},"transitions":[{"name":"VALIDATED","actions":[]}]},{"name":"审核","type":"APPROVE","target":{"type":"GROUP","name":"审核人"},"transitions":[{"name":"APPROVED","actions":[]},{"name":"REJECTED","actions":[]}]},{"name":"签发","type":"APPROVE","target":{"type":"GROUP","name":"签发人"},"transitions":[{"name":"APPROVED","actions":[]},{"name":"REJECTED","actions":[]}]},{"name":"分送","type":"VALIDATE","target":{"type":"GROUP","name":"分送人员"},"transitions":[{"name":"VALIDATED","actions":[]}]}]', CURRENT_TIMESTAMP);

-- Insert "普通审批流程" (General Approval Process)
-- Steps: 起草→审核→审批
INSERT INTO T_ROUTE_MODEL (RTM_ID_C, RTM_NAME_C, RTM_STEPS_C, RTM_CREATEDATE_D) VALUES ('pre-config-general', '普通审批流程', '[{"name":"起草","type":"VALIDATE","target":{"type":"USER","name":"起草人"},"transitions":[{"name":"VALIDATED","actions":[]}]},{"name":"审核","type":"APPROVE","target":{"type":"GROUP","name":"审核人"},"transitions":[{"name":"APPROVED","actions":[]},{"name":"REJECTED","actions":[]}]},{"name":"审批","type":"APPROVE","target":{"type":"GROUP","name":"审批人"},"transitions":[{"name":"APPROVED","actions":[]},{"name":"REJECTED","actions":[]}]}]', CURRENT_TIMESTAMP);

-- Update DB version
update T_CONFIG set CFG_VALUE_C = '35' where CFG_ID_C = 'DB_VERSION';
