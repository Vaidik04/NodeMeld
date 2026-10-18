package org.swarmos.data.local;

import androidx.annotation.NonNull;
import androidx.room.DatabaseConfiguration;
import androidx.room.InvalidationTracker;
import androidx.room.RoomDatabase;
import androidx.room.RoomOpenHelper;
import androidx.room.migration.AutoMigrationSpec;
import androidx.room.migration.Migration;
import androidx.room.util.DBUtil;
import androidx.room.util.TableInfo;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.sqlite.db.SupportSQLiteOpenHelper;
import java.lang.Class;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.processing.Generated;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class SwarmDatabase_Impl extends SwarmDatabase {
  private volatile SessionDao _sessionDao;

  private volatile PeerDao _peerDao;

  private volatile TaskDao _taskDao;

  private volatile ResultDao _resultDao;

  private volatile SessionEventDao _sessionEventDao;

  private volatile BenchmarkDao _benchmarkDao;

  @Override
  @NonNull
  protected SupportSQLiteOpenHelper createOpenHelper(@NonNull final DatabaseConfiguration config) {
    final SupportSQLiteOpenHelper.Callback _openCallback = new RoomOpenHelper(config, new RoomOpenHelper.Delegate(1) {
      @Override
      public void createAllTables(@NonNull final SupportSQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `sessions` (`sessionId` TEXT NOT NULL, `role` TEXT NOT NULL, `state` TEXT NOT NULL, `protocolVersion` INTEGER NOT NULL, `maxWorkers` INTEGER NOT NULL, `includeCoordinatorAsWorker` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `stoppedAt` INTEGER, PRIMARY KEY(`sessionId`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS `peers` (`peerId` TEXT NOT NULL, `sessionId` TEXT NOT NULL, `alias` TEXT NOT NULL, `connectionState` TEXT NOT NULL, `capabilitiesJson` TEXT NOT NULL, `appVersion` TEXT, `protocolVersion` INTEGER NOT NULL, `connectedAt` INTEGER NOT NULL, `disconnectedAt` INTEGER, `lastSafeErrorCode` TEXT, PRIMARY KEY(`peerId`))");
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_peers_sessionId` ON `peers` (`sessionId`)");
        db.execSQL("CREATE TABLE IF NOT EXISTS `tasks` (`taskId` TEXT NOT NULL, `sessionId` TEXT NOT NULL, `localInputPath` TEXT NOT NULL, `inputSizeBytes` INTEGER NOT NULL, `inputSha256` TEXT NOT NULL, `taskType` TEXT NOT NULL, `state` TEXT NOT NULL, `assignedPeerId` TEXT, `currentAttempt` INTEGER NOT NULL, `currentAttemptId` TEXT, `leaseDeadlineMs` INTEGER NOT NULL, `progressStage` TEXT, `failureCode` TEXT, `resultSha256` TEXT, `resultText` TEXT, `processingDurationMs` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `completedAt` INTEGER, PRIMARY KEY(`taskId`))");
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_sessionId` ON `tasks` (`sessionId`)");
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_state` ON `tasks` (`state`)");
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_assignedPeerId` ON `tasks` (`assignedPeerId`)");
        db.execSQL("CREATE TABLE IF NOT EXISTS `results` (`resultId` TEXT NOT NULL, `taskId` TEXT NOT NULL, `attemptId` TEXT NOT NULL, `executorVersion` TEXT NOT NULL, `scriptUsed` TEXT NOT NULL, `text` TEXT NOT NULL, `inputSha256` TEXT NOT NULL, `outputSha256` TEXT NOT NULL, `outputSizeBytes` INTEGER NOT NULL, `processingDurationMs` INTEGER NOT NULL, `sourcePeerId` TEXT NOT NULL, `acceptedAt` INTEGER NOT NULL, PRIMARY KEY(`resultId`))");
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_results_taskId` ON `results` (`taskId`)");
        db.execSQL("CREATE TABLE IF NOT EXISTS `session_events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `sessionId` TEXT NOT NULL, `eventType` TEXT NOT NULL, `taskId` TEXT, `peerId` TEXT, `safeCode` TEXT, `message` TEXT NOT NULL, `timestamp` INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_session_events_sessionId` ON `session_events` (`sessionId`)");
        db.execSQL("CREATE TABLE IF NOT EXISTS `benchmarks` (`runId` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `mode` TEXT NOT NULL, `datasetCount` INTEGER NOT NULL, `totalBytes` INTEGER NOT NULL, `peerCount` INTEGER NOT NULL, `durationMs` INTEGER NOT NULL, `successCount` INTEGER NOT NULL, `failureCount` INTEGER NOT NULL, `retryCount` INTEGER NOT NULL, `speedupRatio` REAL, `throughputTasksPerSec` REAL NOT NULL, `conditions` TEXT NOT NULL, PRIMARY KEY(`runId`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)");
        db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'a56e52488846db5f73594b45a7809dab')");
      }

      @Override
      public void dropAllTables(@NonNull final SupportSQLiteDatabase db) {
        db.execSQL("DROP TABLE IF EXISTS `sessions`");
        db.execSQL("DROP TABLE IF EXISTS `peers`");
        db.execSQL("DROP TABLE IF EXISTS `tasks`");
        db.execSQL("DROP TABLE IF EXISTS `results`");
        db.execSQL("DROP TABLE IF EXISTS `session_events`");
        db.execSQL("DROP TABLE IF EXISTS `benchmarks`");
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onDestructiveMigration(db);
          }
        }
      }

      @Override
      public void onCreate(@NonNull final SupportSQLiteDatabase db) {
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onCreate(db);
          }
        }
      }

      @Override
      public void onOpen(@NonNull final SupportSQLiteDatabase db) {
        mDatabase = db;
        internalInitInvalidationTracker(db);
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onOpen(db);
          }
        }
      }

      @Override
      public void onPreMigrate(@NonNull final SupportSQLiteDatabase db) {
        DBUtil.dropFtsSyncTriggers(db);
      }

      @Override
      public void onPostMigrate(@NonNull final SupportSQLiteDatabase db) {
      }

      @Override
      @NonNull
      public RoomOpenHelper.ValidationResult onValidateSchema(
          @NonNull final SupportSQLiteDatabase db) {
        final HashMap<String, TableInfo.Column> _columnsSessions = new HashMap<String, TableInfo.Column>(8);
        _columnsSessions.put("sessionId", new TableInfo.Column("sessionId", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSessions.put("role", new TableInfo.Column("role", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSessions.put("state", new TableInfo.Column("state", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSessions.put("protocolVersion", new TableInfo.Column("protocolVersion", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSessions.put("maxWorkers", new TableInfo.Column("maxWorkers", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSessions.put("includeCoordinatorAsWorker", new TableInfo.Column("includeCoordinatorAsWorker", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSessions.put("createdAt", new TableInfo.Column("createdAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSessions.put("stoppedAt", new TableInfo.Column("stoppedAt", "INTEGER", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysSessions = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesSessions = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoSessions = new TableInfo("sessions", _columnsSessions, _foreignKeysSessions, _indicesSessions);
        final TableInfo _existingSessions = TableInfo.read(db, "sessions");
        if (!_infoSessions.equals(_existingSessions)) {
          return new RoomOpenHelper.ValidationResult(false, "sessions(org.swarmos.data.local.SessionEntity).\n"
                  + " Expected:\n" + _infoSessions + "\n"
                  + " Found:\n" + _existingSessions);
        }
        final HashMap<String, TableInfo.Column> _columnsPeers = new HashMap<String, TableInfo.Column>(10);
        _columnsPeers.put("peerId", new TableInfo.Column("peerId", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsPeers.put("sessionId", new TableInfo.Column("sessionId", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsPeers.put("alias", new TableInfo.Column("alias", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsPeers.put("connectionState", new TableInfo.Column("connectionState", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsPeers.put("capabilitiesJson", new TableInfo.Column("capabilitiesJson", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsPeers.put("appVersion", new TableInfo.Column("appVersion", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsPeers.put("protocolVersion", new TableInfo.Column("protocolVersion", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsPeers.put("connectedAt", new TableInfo.Column("connectedAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsPeers.put("disconnectedAt", new TableInfo.Column("disconnectedAt", "INTEGER", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsPeers.put("lastSafeErrorCode", new TableInfo.Column("lastSafeErrorCode", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysPeers = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesPeers = new HashSet<TableInfo.Index>(1);
        _indicesPeers.add(new TableInfo.Index("index_peers_sessionId", false, Arrays.asList("sessionId"), Arrays.asList("ASC")));
        final TableInfo _infoPeers = new TableInfo("peers", _columnsPeers, _foreignKeysPeers, _indicesPeers);
        final TableInfo _existingPeers = TableInfo.read(db, "peers");
        if (!_infoPeers.equals(_existingPeers)) {
          return new RoomOpenHelper.ValidationResult(false, "peers(org.swarmos.data.local.PeerEntity).\n"
                  + " Expected:\n" + _infoPeers + "\n"
                  + " Found:\n" + _existingPeers);
        }
        final HashMap<String, TableInfo.Column> _columnsTasks = new HashMap<String, TableInfo.Column>(19);
        _columnsTasks.put("taskId", new TableInfo.Column("taskId", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsTasks.put("sessionId", new TableInfo.Column("sessionId", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsTasks.put("localInputPath", new TableInfo.Column("localInputPath", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsTasks.put("inputSizeBytes", new TableInfo.Column("inputSizeBytes", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsTasks.put("inputSha256", new TableInfo.Column("inputSha256", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsTasks.put("taskType", new TableInfo.Column("taskType", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsTasks.put("state", new TableInfo.Column("state", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsTasks.put("assignedPeerId", new TableInfo.Column("assignedPeerId", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsTasks.put("currentAttempt", new TableInfo.Column("currentAttempt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsTasks.put("currentAttemptId", new TableInfo.Column("currentAttemptId", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsTasks.put("leaseDeadlineMs", new TableInfo.Column("leaseDeadlineMs", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsTasks.put("progressStage", new TableInfo.Column("progressStage", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsTasks.put("failureCode", new TableInfo.Column("failureCode", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsTasks.put("resultSha256", new TableInfo.Column("resultSha256", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsTasks.put("resultText", new TableInfo.Column("resultText", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsTasks.put("processingDurationMs", new TableInfo.Column("processingDurationMs", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsTasks.put("createdAt", new TableInfo.Column("createdAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsTasks.put("updatedAt", new TableInfo.Column("updatedAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsTasks.put("completedAt", new TableInfo.Column("completedAt", "INTEGER", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysTasks = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesTasks = new HashSet<TableInfo.Index>(3);
        _indicesTasks.add(new TableInfo.Index("index_tasks_sessionId", false, Arrays.asList("sessionId"), Arrays.asList("ASC")));
        _indicesTasks.add(new TableInfo.Index("index_tasks_state", false, Arrays.asList("state"), Arrays.asList("ASC")));
        _indicesTasks.add(new TableInfo.Index("index_tasks_assignedPeerId", false, Arrays.asList("assignedPeerId"), Arrays.asList("ASC")));
        final TableInfo _infoTasks = new TableInfo("tasks", _columnsTasks, _foreignKeysTasks, _indicesTasks);
        final TableInfo _existingTasks = TableInfo.read(db, "tasks");
        if (!_infoTasks.equals(_existingTasks)) {
          return new RoomOpenHelper.ValidationResult(false, "tasks(org.swarmos.data.local.TaskEntity).\n"
                  + " Expected:\n" + _infoTasks + "\n"
                  + " Found:\n" + _existingTasks);
        }
        final HashMap<String, TableInfo.Column> _columnsResults = new HashMap<String, TableInfo.Column>(12);
        _columnsResults.put("resultId", new TableInfo.Column("resultId", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsResults.put("taskId", new TableInfo.Column("taskId", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsResults.put("attemptId", new TableInfo.Column("attemptId", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsResults.put("executorVersion", new TableInfo.Column("executorVersion", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsResults.put("scriptUsed", new TableInfo.Column("scriptUsed", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsResults.put("text", new TableInfo.Column("text", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsResults.put("inputSha256", new TableInfo.Column("inputSha256", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsResults.put("outputSha256", new TableInfo.Column("outputSha256", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsResults.put("outputSizeBytes", new TableInfo.Column("outputSizeBytes", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsResults.put("processingDurationMs", new TableInfo.Column("processingDurationMs", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsResults.put("sourcePeerId", new TableInfo.Column("sourcePeerId", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsResults.put("acceptedAt", new TableInfo.Column("acceptedAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysResults = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesResults = new HashSet<TableInfo.Index>(1);
        _indicesResults.add(new TableInfo.Index("index_results_taskId", true, Arrays.asList("taskId"), Arrays.asList("ASC")));
        final TableInfo _infoResults = new TableInfo("results", _columnsResults, _foreignKeysResults, _indicesResults);
        final TableInfo _existingResults = TableInfo.read(db, "results");
        if (!_infoResults.equals(_existingResults)) {
          return new RoomOpenHelper.ValidationResult(false, "results(org.swarmos.data.local.ResultEntity).\n"
                  + " Expected:\n" + _infoResults + "\n"
                  + " Found:\n" + _existingResults);
        }
        final HashMap<String, TableInfo.Column> _columnsSessionEvents = new HashMap<String, TableInfo.Column>(8);
        _columnsSessionEvents.put("id", new TableInfo.Column("id", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSessionEvents.put("sessionId", new TableInfo.Column("sessionId", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSessionEvents.put("eventType", new TableInfo.Column("eventType", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSessionEvents.put("taskId", new TableInfo.Column("taskId", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSessionEvents.put("peerId", new TableInfo.Column("peerId", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSessionEvents.put("safeCode", new TableInfo.Column("safeCode", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSessionEvents.put("message", new TableInfo.Column("message", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSessionEvents.put("timestamp", new TableInfo.Column("timestamp", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysSessionEvents = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesSessionEvents = new HashSet<TableInfo.Index>(1);
        _indicesSessionEvents.add(new TableInfo.Index("index_session_events_sessionId", false, Arrays.asList("sessionId"), Arrays.asList("ASC")));
        final TableInfo _infoSessionEvents = new TableInfo("session_events", _columnsSessionEvents, _foreignKeysSessionEvents, _indicesSessionEvents);
        final TableInfo _existingSessionEvents = TableInfo.read(db, "session_events");
        if (!_infoSessionEvents.equals(_existingSessionEvents)) {
          return new RoomOpenHelper.ValidationResult(false, "session_events(org.swarmos.data.local.SessionEventEntity).\n"
                  + " Expected:\n" + _infoSessionEvents + "\n"
                  + " Found:\n" + _existingSessionEvents);
        }
        final HashMap<String, TableInfo.Column> _columnsBenchmarks = new HashMap<String, TableInfo.Column>(13);
        _columnsBenchmarks.put("runId", new TableInfo.Column("runId", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsBenchmarks.put("timestamp", new TableInfo.Column("timestamp", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsBenchmarks.put("mode", new TableInfo.Column("mode", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsBenchmarks.put("datasetCount", new TableInfo.Column("datasetCount", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsBenchmarks.put("totalBytes", new TableInfo.Column("totalBytes", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsBenchmarks.put("peerCount", new TableInfo.Column("peerCount", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsBenchmarks.put("durationMs", new TableInfo.Column("durationMs", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsBenchmarks.put("successCount", new TableInfo.Column("successCount", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsBenchmarks.put("failureCount", new TableInfo.Column("failureCount", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsBenchmarks.put("retryCount", new TableInfo.Column("retryCount", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsBenchmarks.put("speedupRatio", new TableInfo.Column("speedupRatio", "REAL", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsBenchmarks.put("throughputTasksPerSec", new TableInfo.Column("throughputTasksPerSec", "REAL", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsBenchmarks.put("conditions", new TableInfo.Column("conditions", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysBenchmarks = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesBenchmarks = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoBenchmarks = new TableInfo("benchmarks", _columnsBenchmarks, _foreignKeysBenchmarks, _indicesBenchmarks);
        final TableInfo _existingBenchmarks = TableInfo.read(db, "benchmarks");
        if (!_infoBenchmarks.equals(_existingBenchmarks)) {
          return new RoomOpenHelper.ValidationResult(false, "benchmarks(org.swarmos.data.local.BenchmarkRunEntity).\n"
                  + " Expected:\n" + _infoBenchmarks + "\n"
                  + " Found:\n" + _existingBenchmarks);
        }
        return new RoomOpenHelper.ValidationResult(true, null);
      }
    }, "a56e52488846db5f73594b45a7809dab", "4dd4665cafb64878e2fdab518e3bb611");
    final SupportSQLiteOpenHelper.Configuration _sqliteConfig = SupportSQLiteOpenHelper.Configuration.builder(config.context).name(config.name).callback(_openCallback).build();
    final SupportSQLiteOpenHelper _helper = config.sqliteOpenHelperFactory.create(_sqliteConfig);
    return _helper;
  }

  @Override
  @NonNull
  protected InvalidationTracker createInvalidationTracker() {
    final HashMap<String, String> _shadowTablesMap = new HashMap<String, String>(0);
    final HashMap<String, Set<String>> _viewTables = new HashMap<String, Set<String>>(0);
    return new InvalidationTracker(this, _shadowTablesMap, _viewTables, "sessions","peers","tasks","results","session_events","benchmarks");
  }

  @Override
  public void clearAllTables() {
    super.assertNotMainThread();
    final SupportSQLiteDatabase _db = super.getOpenHelper().getWritableDatabase();
    try {
      super.beginTransaction();
      _db.execSQL("DELETE FROM `sessions`");
      _db.execSQL("DELETE FROM `peers`");
      _db.execSQL("DELETE FROM `tasks`");
      _db.execSQL("DELETE FROM `results`");
      _db.execSQL("DELETE FROM `session_events`");
      _db.execSQL("DELETE FROM `benchmarks`");
      super.setTransactionSuccessful();
    } finally {
      super.endTransaction();
      _db.query("PRAGMA wal_checkpoint(FULL)").close();
      if (!_db.inTransaction()) {
        _db.execSQL("VACUUM");
      }
    }
  }

  @Override
  @NonNull
  protected Map<Class<?>, List<Class<?>>> getRequiredTypeConverters() {
    final HashMap<Class<?>, List<Class<?>>> _typeConvertersMap = new HashMap<Class<?>, List<Class<?>>>();
    _typeConvertersMap.put(SessionDao.class, SessionDao_Impl.getRequiredConverters());
    _typeConvertersMap.put(PeerDao.class, PeerDao_Impl.getRequiredConverters());
    _typeConvertersMap.put(TaskDao.class, TaskDao_Impl.getRequiredConverters());
    _typeConvertersMap.put(ResultDao.class, ResultDao_Impl.getRequiredConverters());
    _typeConvertersMap.put(SessionEventDao.class, SessionEventDao_Impl.getRequiredConverters());
    _typeConvertersMap.put(BenchmarkDao.class, BenchmarkDao_Impl.getRequiredConverters());
    return _typeConvertersMap;
  }

  @Override
  @NonNull
  public Set<Class<? extends AutoMigrationSpec>> getRequiredAutoMigrationSpecs() {
    final HashSet<Class<? extends AutoMigrationSpec>> _autoMigrationSpecsSet = new HashSet<Class<? extends AutoMigrationSpec>>();
    return _autoMigrationSpecsSet;
  }

  @Override
  @NonNull
  public List<Migration> getAutoMigrations(
      @NonNull final Map<Class<? extends AutoMigrationSpec>, AutoMigrationSpec> autoMigrationSpecs) {
    final List<Migration> _autoMigrations = new ArrayList<Migration>();
    return _autoMigrations;
  }

  @Override
  public SessionDao sessionDao() {
    if (_sessionDao != null) {
      return _sessionDao;
    } else {
      synchronized(this) {
        if(_sessionDao == null) {
          _sessionDao = new SessionDao_Impl(this);
        }
        return _sessionDao;
      }
    }
  }

  @Override
  public PeerDao peerDao() {
    if (_peerDao != null) {
      return _peerDao;
    } else {
      synchronized(this) {
        if(_peerDao == null) {
          _peerDao = new PeerDao_Impl(this);
        }
        return _peerDao;
      }
    }
  }

  @Override
  public TaskDao taskDao() {
    if (_taskDao != null) {
      return _taskDao;
    } else {
      synchronized(this) {
        if(_taskDao == null) {
          _taskDao = new TaskDao_Impl(this);
        }
        return _taskDao;
      }
    }
  }

  @Override
  public ResultDao resultDao() {
    if (_resultDao != null) {
      return _resultDao;
    } else {
      synchronized(this) {
        if(_resultDao == null) {
          _resultDao = new ResultDao_Impl(this);
        }
        return _resultDao;
      }
    }
  }

  @Override
  public SessionEventDao sessionEventDao() {
    if (_sessionEventDao != null) {
      return _sessionEventDao;
    } else {
      synchronized(this) {
        if(_sessionEventDao == null) {
          _sessionEventDao = new SessionEventDao_Impl(this);
        }
        return _sessionEventDao;
      }
    }
  }

  @Override
  public BenchmarkDao benchmarkDao() {
    if (_benchmarkDao != null) {
      return _benchmarkDao;
    } else {
      synchronized(this) {
        if(_benchmarkDao == null) {
          _benchmarkDao = new BenchmarkDao_Impl(this);
        }
        return _benchmarkDao;
      }
    }
  }
}
