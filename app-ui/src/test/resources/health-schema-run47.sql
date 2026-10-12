-- SYNTHETIC schema fixture. Exact v1 DDL from run47 source 151bb603; no user data.
CREATE TABLE imports(id TEXT PRIMARY KEY NOT NULL,payload TEXT NOT NULL);
CREATE TABLE pages(id TEXT PRIMARY KEY NOT NULL,runId TEXT NOT NULL,ordinal INTEGER NOT NULL,task TEXT NOT NULL,nextHash TEXT,byteCount INTEGER NOT NULL,digest TEXT NOT NULL,UNIQUE(runId,ordinal));
CREATE INDEX pages_run ON pages(runId,ordinal);
CREATE INDEX pages_token ON pages(runId,task,nextHash);
CREATE TABLE chunks(pageId TEXT NOT NULL,n INTEGER NOT NULL,body BLOB NOT NULL,PRIMARY KEY(pageId,n));
CREATE TABLE revisions(id TEXT PRIMARY KEY NOT NULL,recordKey TEXT NOT NULL,pageId TEXT NOT NULL,item INTEGER NOT NULL,startSecond INTEGER NOT NULL,endSecond INTEGER NOT NULL,decision TEXT NOT NULL);
CREATE INDEX revisions_time ON revisions(startSecond,endSecond);
CREATE INDEX revisions_key ON revisions(recordKey);
CREATE TABLE heads(recordKey TEXT PRIMARY KEY NOT NULL,revision TEXT,deleted INTEGER NOT NULL,deletedAt TEXT);
CREATE TABLE links(parentKey TEXT NOT NULL,childKey TEXT NOT NULL,rule TEXT NOT NULL,PRIMARY KEY(parentKey,childKey,rule));
CREATE TABLE settings(name TEXT PRIMARY KEY NOT NULL,payload TEXT NOT NULL);
