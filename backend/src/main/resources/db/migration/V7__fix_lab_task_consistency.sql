-- V7：修复「任务描述与实际环境不一致」的任务种子
-- 1) 端口冲突排查：故障描述是「8080 端口被残留进程占用，新应用启动失败」，
--    原种子既没有占用端口的进程，his-app 也仍在运行，导致目标状态一开始就已满足。
UPDATE lab_task
SET initial_state = '[{"op":"stop_service","name":"his-app"},{"op":"spawn_process","command":"java -jar old-app.jar","cpu":10,"mem":300,"port":8080}]'
WHERE title = '端口冲突排查';

-- 2) 用户与授权管理：原目标条件只校验 hospital 库存在（初始即满足，等于无需操作即可完成），
--    改为校验任务要求创建的 app_user 账号真实存在。
UPDATE lab_task
SET target_state = '[{"type":"mysql_user","name":"app_user","exists":true}]'
WHERE title = '用户与授权管理';
