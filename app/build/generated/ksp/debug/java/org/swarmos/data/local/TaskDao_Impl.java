package org.swarmos.data.local;

import android.database.Cursor;
import android.os.CancellationSignal;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.CoroutinesRoom;
import androidx.room.EntityDeletionOrUpdateAdapter;
import androidx.room.EntityInsertionAdapter;
import androidx.room.RoomDatabase;
import androidx.room.RoomSQLiteQuery;
import androidx.room.SharedSQLiteStatement;
import androidx.room.util.CursorUtil;
import androidx.room.util.DBUtil;
import androidx.sqlite.db.SupportSQLiteStatement;
import java.lang.Class;
import java.lang.Exception;
import java.lang.Integer;
import java.lang.Long;
import java.lang.Object;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import javax.annotation.processing.Generated;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlinx.coroutines.flow.Flow;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class TaskDao_Impl implements TaskDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<TaskEntity> __insertionAdapterOfTaskEntity;

  private final EntityDeletionOrUpdateAdapter<TaskEntity> __updateAdapterOfTaskEntity;

  private final SharedSQLiteStatement __preparedStmtOfRequeueUnfinishedTasks;

  private final SharedSQLiteStatement __preparedStmtOfCancelTask;

  private final SharedSQLiteStatement __preparedStmtOfDeleteTasksForSession;

  private final SharedSQLiteStatement __preparedStmtOfClearAllTasks;

  public TaskDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfTaskEntity = new EntityInsertionAdapter<TaskEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `tasks` (`taskId`,`sessionId`,`localInputPath`,`inputSizeBytes`,`inputSha256`,`taskType`,`state`,`assignedPeerId`,`currentAttempt`,`currentAttemptId`,`leaseDeadlineMs`,`progressStage`,`failureCode`,`resultSha256`,`resultText`,`processingDurationMs`,`createdAt`,`updatedAt`,`completedAt`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final TaskEntity entity) {
        statement.bindString(1, entity.getTaskId());
        statement.bindString(2, entity.getSessionId());
        statement.bindString(3, entity.getLocalInputPath());
        statement.bindLong(4, entity.getInputSizeBytes());
        statement.bindString(5, entity.getInputSha256());
        statement.bindString(6, entity.getTaskType());
        statement.bindString(7, entity.getState());
        if (entity.getAssignedPeerId() == null) {
          statement.bindNull(8);
        } else {
          statement.bindString(8, entity.getAssignedPeerId());
        }
        statement.bindLong(9, entity.getCurrentAttempt());
        if (entity.getCurrentAttemptId() == null) {
          statement.bindNull(10);
        } else {
          statement.bindString(10, entity.getCurrentAttemptId());
        }
        statement.bindLong(11, entity.getLeaseDeadlineMs());
        if (entity.getProgressStage() == null) {
          statement.bindNull(12);
        } else {
          statement.bindString(12, entity.getProgressStage());
        }
        if (entity.getFailureCode() == null) {
          statement.bindNull(13);
        } else {
          statement.bindString(13, entity.getFailureCode());
        }
        if (entity.getResultSha256() == null) {
          statement.bindNull(14);
        } else {
          statement.bindString(14, entity.getResultSha256());
        }
        if (entity.getResultText() == null) {
          statement.bindNull(15);
        } else {
          statement.bindString(15, entity.getResultText());
        }
        statement.bindLong(16, entity.getProcessingDurationMs());
        statement.bindLong(17, entity.getCreatedAt());
        statement.bindLong(18, entity.getUpdatedAt());
        if (entity.getCompletedAt() == null) {
          statement.bindNull(19);
        } else {
          statement.bindLong(19, entity.getCompletedAt());
        }
      }
    };
    this.__updateAdapterOfTaskEntity = new EntityDeletionOrUpdateAdapter<TaskEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "UPDATE OR ABORT `tasks` SET `taskId` = ?,`sessionId` = ?,`localInputPath` = ?,`inputSizeBytes` = ?,`inputSha256` = ?,`taskType` = ?,`state` = ?,`assignedPeerId` = ?,`currentAttempt` = ?,`currentAttemptId` = ?,`leaseDeadlineMs` = ?,`progressStage` = ?,`failureCode` = ?,`resultSha256` = ?,`resultText` = ?,`processingDurationMs` = ?,`createdAt` = ?,`updatedAt` = ?,`completedAt` = ? WHERE `taskId` = ?";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final TaskEntity entity) {
        statement.bindString(1, entity.getTaskId());
        statement.bindString(2, entity.getSessionId());
        statement.bindString(3, entity.getLocalInputPath());
        statement.bindLong(4, entity.getInputSizeBytes());
        statement.bindString(5, entity.getInputSha256());
        statement.bindString(6, entity.getTaskType());
        statement.bindString(7, entity.getState());
        if (entity.getAssignedPeerId() == null) {
          statement.bindNull(8);
        } else {
          statement.bindString(8, entity.getAssignedPeerId());
        }
        statement.bindLong(9, entity.getCurrentAttempt());
        if (entity.getCurrentAttemptId() == null) {
          statement.bindNull(10);
        } else {
          statement.bindString(10, entity.getCurrentAttemptId());
        }
        statement.bindLong(11, entity.getLeaseDeadlineMs());
        if (entity.getProgressStage() == null) {
          statement.bindNull(12);
        } else {
          statement.bindString(12, entity.getProgressStage());
        }
        if (entity.getFailureCode() == null) {
          statement.bindNull(13);
        } else {
          statement.bindString(13, entity.getFailureCode());
        }
        if (entity.getResultSha256() == null) {
          statement.bindNull(14);
        } else {
          statement.bindString(14, entity.getResultSha256());
        }
        if (entity.getResultText() == null) {
          statement.bindNull(15);
        } else {
          statement.bindString(15, entity.getResultText());
        }
        statement.bindLong(16, entity.getProcessingDurationMs());
        statement.bindLong(17, entity.getCreatedAt());
        statement.bindLong(18, entity.getUpdatedAt());
        if (entity.getCompletedAt() == null) {
          statement.bindNull(19);
        } else {
          statement.bindLong(19, entity.getCompletedAt());
        }
        statement.bindString(20, entity.getTaskId());
      }
    };
    this.__preparedStmtOfRequeueUnfinishedTasks = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "UPDATE tasks SET state = 'QUEUED', assignedPeerId = NULL, currentAttemptId = NULL, leaseDeadlineMs = 0, progressStage = 'REQUEUED', updatedAt = ? WHERE sessionId = ? AND state IN ('OFFERED', 'ACCEPTED', 'RUNNING')";
        return _query;
      }
    };
    this.__preparedStmtOfCancelTask = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "UPDATE tasks SET state = 'CANCELED', completedAt = ?, updatedAt = ? WHERE taskId = ?";
        return _query;
      }
    };
    this.__preparedStmtOfDeleteTasksForSession = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM tasks WHERE sessionId = ?";
        return _query;
      }
    };
    this.__preparedStmtOfClearAllTasks = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM tasks";
        return _query;
      }
    };
  }

  @Override
  public Object insertTask(final TaskEntity task, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfTaskEntity.insert(task);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object insertTasks(final List<TaskEntity> tasks,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfTaskEntity.insert(tasks);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object updateTask(final TaskEntity task, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __updateAdapterOfTaskEntity.handle(task);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object requeueUnfinishedTasks(final String sessionId, final long nowMs,
      final Continuation<? super Integer> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Integer>() {
      @Override
      @NonNull
      public Integer call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfRequeueUnfinishedTasks.acquire();
        int _argIndex = 1;
        _stmt.bindLong(_argIndex, nowMs);
        _argIndex = 2;
        _stmt.bindString(_argIndex, sessionId);
        try {
          __db.beginTransaction();
          try {
            final Integer _result = _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return _result;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfRequeueUnfinishedTasks.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object cancelTask(final String taskId, final long nowMs,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfCancelTask.acquire();
        int _argIndex = 1;
        _stmt.bindLong(_argIndex, nowMs);
        _argIndex = 2;
        _stmt.bindLong(_argIndex, nowMs);
        _argIndex = 3;
        _stmt.bindString(_argIndex, taskId);
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfCancelTask.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteTasksForSession(final String sessionId,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDeleteTasksForSession.acquire();
        int _argIndex = 1;
        _stmt.bindString(_argIndex, sessionId);
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfDeleteTasksForSession.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object clearAllTasks(final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfClearAllTasks.acquire();
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfClearAllTasks.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object getTaskById(final String taskId,
      final Continuation<? super TaskEntity> $completion) {
    final String _sql = "SELECT * FROM tasks WHERE taskId = ? LIMIT 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, taskId);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<TaskEntity>() {
      @Override
      @Nullable
      public TaskEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfTaskId = CursorUtil.getColumnIndexOrThrow(_cursor, "taskId");
          final int _cursorIndexOfSessionId = CursorUtil.getColumnIndexOrThrow(_cursor, "sessionId");
          final int _cursorIndexOfLocalInputPath = CursorUtil.getColumnIndexOrThrow(_cursor, "localInputPath");
          final int _cursorIndexOfInputSizeBytes = CursorUtil.getColumnIndexOrThrow(_cursor, "inputSizeBytes");
          final int _cursorIndexOfInputSha256 = CursorUtil.getColumnIndexOrThrow(_cursor, "inputSha256");
          final int _cursorIndexOfTaskType = CursorUtil.getColumnIndexOrThrow(_cursor, "taskType");
          final int _cursorIndexOfState = CursorUtil.getColumnIndexOrThrow(_cursor, "state");
          final int _cursorIndexOfAssignedPeerId = CursorUtil.getColumnIndexOrThrow(_cursor, "assignedPeerId");
          final int _cursorIndexOfCurrentAttempt = CursorUtil.getColumnIndexOrThrow(_cursor, "currentAttempt");
          final int _cursorIndexOfCurrentAttemptId = CursorUtil.getColumnIndexOrThrow(_cursor, "currentAttemptId");
          final int _cursorIndexOfLeaseDeadlineMs = CursorUtil.getColumnIndexOrThrow(_cursor, "leaseDeadlineMs");
          final int _cursorIndexOfProgressStage = CursorUtil.getColumnIndexOrThrow(_cursor, "progressStage");
          final int _cursorIndexOfFailureCode = CursorUtil.getColumnIndexOrThrow(_cursor, "failureCode");
          final int _cursorIndexOfResultSha256 = CursorUtil.getColumnIndexOrThrow(_cursor, "resultSha256");
          final int _cursorIndexOfResultText = CursorUtil.getColumnIndexOrThrow(_cursor, "resultText");
          final int _cursorIndexOfProcessingDurationMs = CursorUtil.getColumnIndexOrThrow(_cursor, "processingDurationMs");
          final int _cursorIndexOfCreatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "createdAt");
          final int _cursorIndexOfUpdatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "updatedAt");
          final int _cursorIndexOfCompletedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "completedAt");
          final TaskEntity _result;
          if (_cursor.moveToFirst()) {
            final String _tmpTaskId;
            _tmpTaskId = _cursor.getString(_cursorIndexOfTaskId);
            final String _tmpSessionId;
            _tmpSessionId = _cursor.getString(_cursorIndexOfSessionId);
            final String _tmpLocalInputPath;
            _tmpLocalInputPath = _cursor.getString(_cursorIndexOfLocalInputPath);
            final long _tmpInputSizeBytes;
            _tmpInputSizeBytes = _cursor.getLong(_cursorIndexOfInputSizeBytes);
            final String _tmpInputSha256;
            _tmpInputSha256 = _cursor.getString(_cursorIndexOfInputSha256);
            final String _tmpTaskType;
            _tmpTaskType = _cursor.getString(_cursorIndexOfTaskType);
            final String _tmpState;
            _tmpState = _cursor.getString(_cursorIndexOfState);
            final String _tmpAssignedPeerId;
            if (_cursor.isNull(_cursorIndexOfAssignedPeerId)) {
              _tmpAssignedPeerId = null;
            } else {
              _tmpAssignedPeerId = _cursor.getString(_cursorIndexOfAssignedPeerId);
            }
            final int _tmpCurrentAttempt;
            _tmpCurrentAttempt = _cursor.getInt(_cursorIndexOfCurrentAttempt);
            final String _tmpCurrentAttemptId;
            if (_cursor.isNull(_cursorIndexOfCurrentAttemptId)) {
              _tmpCurrentAttemptId = null;
            } else {
              _tmpCurrentAttemptId = _cursor.getString(_cursorIndexOfCurrentAttemptId);
            }
            final long _tmpLeaseDeadlineMs;
            _tmpLeaseDeadlineMs = _cursor.getLong(_cursorIndexOfLeaseDeadlineMs);
            final String _tmpProgressStage;
            if (_cursor.isNull(_cursorIndexOfProgressStage)) {
              _tmpProgressStage = null;
            } else {
              _tmpProgressStage = _cursor.getString(_cursorIndexOfProgressStage);
            }
            final String _tmpFailureCode;
            if (_cursor.isNull(_cursorIndexOfFailureCode)) {
              _tmpFailureCode = null;
            } else {
              _tmpFailureCode = _cursor.getString(_cursorIndexOfFailureCode);
            }
            final String _tmpResultSha256;
            if (_cursor.isNull(_cursorIndexOfResultSha256)) {
              _tmpResultSha256 = null;
            } else {
              _tmpResultSha256 = _cursor.getString(_cursorIndexOfResultSha256);
            }
            final String _tmpResultText;
            if (_cursor.isNull(_cursorIndexOfResultText)) {
              _tmpResultText = null;
            } else {
              _tmpResultText = _cursor.getString(_cursorIndexOfResultText);
            }
            final long _tmpProcessingDurationMs;
            _tmpProcessingDurationMs = _cursor.getLong(_cursorIndexOfProcessingDurationMs);
            final long _tmpCreatedAt;
            _tmpCreatedAt = _cursor.getLong(_cursorIndexOfCreatedAt);
            final long _tmpUpdatedAt;
            _tmpUpdatedAt = _cursor.getLong(_cursorIndexOfUpdatedAt);
            final Long _tmpCompletedAt;
            if (_cursor.isNull(_cursorIndexOfCompletedAt)) {
              _tmpCompletedAt = null;
            } else {
              _tmpCompletedAt = _cursor.getLong(_cursorIndexOfCompletedAt);
            }
            _result = new TaskEntity(_tmpTaskId,_tmpSessionId,_tmpLocalInputPath,_tmpInputSizeBytes,_tmpInputSha256,_tmpTaskType,_tmpState,_tmpAssignedPeerId,_tmpCurrentAttempt,_tmpCurrentAttemptId,_tmpLeaseDeadlineMs,_tmpProgressStage,_tmpFailureCode,_tmpResultSha256,_tmpResultText,_tmpProcessingDurationMs,_tmpCreatedAt,_tmpUpdatedAt,_tmpCompletedAt);
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<TaskEntity>> getTasksForSession(final String sessionId) {
    final String _sql = "SELECT * FROM tasks WHERE sessionId = ? ORDER BY createdAt ASC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, sessionId);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"tasks"}, new Callable<List<TaskEntity>>() {
      @Override
      @NonNull
      public List<TaskEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfTaskId = CursorUtil.getColumnIndexOrThrow(_cursor, "taskId");
          final int _cursorIndexOfSessionId = CursorUtil.getColumnIndexOrThrow(_cursor, "sessionId");
          final int _cursorIndexOfLocalInputPath = CursorUtil.getColumnIndexOrThrow(_cursor, "localInputPath");
          final int _cursorIndexOfInputSizeBytes = CursorUtil.getColumnIndexOrThrow(_cursor, "inputSizeBytes");
          final int _cursorIndexOfInputSha256 = CursorUtil.getColumnIndexOrThrow(_cursor, "inputSha256");
          final int _cursorIndexOfTaskType = CursorUtil.getColumnIndexOrThrow(_cursor, "taskType");
          final int _cursorIndexOfState = CursorUtil.getColumnIndexOrThrow(_cursor, "state");
          final int _cursorIndexOfAssignedPeerId = CursorUtil.getColumnIndexOrThrow(_cursor, "assignedPeerId");
          final int _cursorIndexOfCurrentAttempt = CursorUtil.getColumnIndexOrThrow(_cursor, "currentAttempt");
          final int _cursorIndexOfCurrentAttemptId = CursorUtil.getColumnIndexOrThrow(_cursor, "currentAttemptId");
          final int _cursorIndexOfLeaseDeadlineMs = CursorUtil.getColumnIndexOrThrow(_cursor, "leaseDeadlineMs");
          final int _cursorIndexOfProgressStage = CursorUtil.getColumnIndexOrThrow(_cursor, "progressStage");
          final int _cursorIndexOfFailureCode = CursorUtil.getColumnIndexOrThrow(_cursor, "failureCode");
          final int _cursorIndexOfResultSha256 = CursorUtil.getColumnIndexOrThrow(_cursor, "resultSha256");
          final int _cursorIndexOfResultText = CursorUtil.getColumnIndexOrThrow(_cursor, "resultText");
          final int _cursorIndexOfProcessingDurationMs = CursorUtil.getColumnIndexOrThrow(_cursor, "processingDurationMs");
          final int _cursorIndexOfCreatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "createdAt");
          final int _cursorIndexOfUpdatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "updatedAt");
          final int _cursorIndexOfCompletedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "completedAt");
          final List<TaskEntity> _result = new ArrayList<TaskEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final TaskEntity _item;
            final String _tmpTaskId;
            _tmpTaskId = _cursor.getString(_cursorIndexOfTaskId);
            final String _tmpSessionId;
            _tmpSessionId = _cursor.getString(_cursorIndexOfSessionId);
            final String _tmpLocalInputPath;
            _tmpLocalInputPath = _cursor.getString(_cursorIndexOfLocalInputPath);
            final long _tmpInputSizeBytes;
            _tmpInputSizeBytes = _cursor.getLong(_cursorIndexOfInputSizeBytes);
            final String _tmpInputSha256;
            _tmpInputSha256 = _cursor.getString(_cursorIndexOfInputSha256);
            final String _tmpTaskType;
            _tmpTaskType = _cursor.getString(_cursorIndexOfTaskType);
            final String _tmpState;
            _tmpState = _cursor.getString(_cursorIndexOfState);
            final String _tmpAssignedPeerId;
            if (_cursor.isNull(_cursorIndexOfAssignedPeerId)) {
              _tmpAssignedPeerId = null;
            } else {
              _tmpAssignedPeerId = _cursor.getString(_cursorIndexOfAssignedPeerId);
            }
            final int _tmpCurrentAttempt;
            _tmpCurrentAttempt = _cursor.getInt(_cursorIndexOfCurrentAttempt);
            final String _tmpCurrentAttemptId;
            if (_cursor.isNull(_cursorIndexOfCurrentAttemptId)) {
              _tmpCurrentAttemptId = null;
            } else {
              _tmpCurrentAttemptId = _cursor.getString(_cursorIndexOfCurrentAttemptId);
            }
            final long _tmpLeaseDeadlineMs;
            _tmpLeaseDeadlineMs = _cursor.getLong(_cursorIndexOfLeaseDeadlineMs);
            final String _tmpProgressStage;
            if (_cursor.isNull(_cursorIndexOfProgressStage)) {
              _tmpProgressStage = null;
            } else {
              _tmpProgressStage = _cursor.getString(_cursorIndexOfProgressStage);
            }
            final String _tmpFailureCode;
            if (_cursor.isNull(_cursorIndexOfFailureCode)) {
              _tmpFailureCode = null;
            } else {
              _tmpFailureCode = _cursor.getString(_cursorIndexOfFailureCode);
            }
            final String _tmpResultSha256;
            if (_cursor.isNull(_cursorIndexOfResultSha256)) {
              _tmpResultSha256 = null;
            } else {
              _tmpResultSha256 = _cursor.getString(_cursorIndexOfResultSha256);
            }
            final String _tmpResultText;
            if (_cursor.isNull(_cursorIndexOfResultText)) {
              _tmpResultText = null;
            } else {
              _tmpResultText = _cursor.getString(_cursorIndexOfResultText);
            }
            final long _tmpProcessingDurationMs;
            _tmpProcessingDurationMs = _cursor.getLong(_cursorIndexOfProcessingDurationMs);
            final long _tmpCreatedAt;
            _tmpCreatedAt = _cursor.getLong(_cursorIndexOfCreatedAt);
            final long _tmpUpdatedAt;
            _tmpUpdatedAt = _cursor.getLong(_cursorIndexOfUpdatedAt);
            final Long _tmpCompletedAt;
            if (_cursor.isNull(_cursorIndexOfCompletedAt)) {
              _tmpCompletedAt = null;
            } else {
              _tmpCompletedAt = _cursor.getLong(_cursorIndexOfCompletedAt);
            }
            _item = new TaskEntity(_tmpTaskId,_tmpSessionId,_tmpLocalInputPath,_tmpInputSizeBytes,_tmpInputSha256,_tmpTaskType,_tmpState,_tmpAssignedPeerId,_tmpCurrentAttempt,_tmpCurrentAttemptId,_tmpLeaseDeadlineMs,_tmpProgressStage,_tmpFailureCode,_tmpResultSha256,_tmpResultText,_tmpProcessingDurationMs,_tmpCreatedAt,_tmpUpdatedAt,_tmpCompletedAt);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Object getTasksForSessionOnce(final String sessionId,
      final Continuation<? super List<TaskEntity>> $completion) {
    final String _sql = "SELECT * FROM tasks WHERE sessionId = ? ORDER BY createdAt ASC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, sessionId);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<TaskEntity>>() {
      @Override
      @NonNull
      public List<TaskEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfTaskId = CursorUtil.getColumnIndexOrThrow(_cursor, "taskId");
          final int _cursorIndexOfSessionId = CursorUtil.getColumnIndexOrThrow(_cursor, "sessionId");
          final int _cursorIndexOfLocalInputPath = CursorUtil.getColumnIndexOrThrow(_cursor, "localInputPath");
          final int _cursorIndexOfInputSizeBytes = CursorUtil.getColumnIndexOrThrow(_cursor, "inputSizeBytes");
          final int _cursorIndexOfInputSha256 = CursorUtil.getColumnIndexOrThrow(_cursor, "inputSha256");
          final int _cursorIndexOfTaskType = CursorUtil.getColumnIndexOrThrow(_cursor, "taskType");
          final int _cursorIndexOfState = CursorUtil.getColumnIndexOrThrow(_cursor, "state");
          final int _cursorIndexOfAssignedPeerId = CursorUtil.getColumnIndexOrThrow(_cursor, "assignedPeerId");
          final int _cursorIndexOfCurrentAttempt = CursorUtil.getColumnIndexOrThrow(_cursor, "currentAttempt");
          final int _cursorIndexOfCurrentAttemptId = CursorUtil.getColumnIndexOrThrow(_cursor, "currentAttemptId");
          final int _cursorIndexOfLeaseDeadlineMs = CursorUtil.getColumnIndexOrThrow(_cursor, "leaseDeadlineMs");
          final int _cursorIndexOfProgressStage = CursorUtil.getColumnIndexOrThrow(_cursor, "progressStage");
          final int _cursorIndexOfFailureCode = CursorUtil.getColumnIndexOrThrow(_cursor, "failureCode");
          final int _cursorIndexOfResultSha256 = CursorUtil.getColumnIndexOrThrow(_cursor, "resultSha256");
          final int _cursorIndexOfResultText = CursorUtil.getColumnIndexOrThrow(_cursor, "resultText");
          final int _cursorIndexOfProcessingDurationMs = CursorUtil.getColumnIndexOrThrow(_cursor, "processingDurationMs");
          final int _cursorIndexOfCreatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "createdAt");
          final int _cursorIndexOfUpdatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "updatedAt");
          final int _cursorIndexOfCompletedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "completedAt");
          final List<TaskEntity> _result = new ArrayList<TaskEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final TaskEntity _item;
            final String _tmpTaskId;
            _tmpTaskId = _cursor.getString(_cursorIndexOfTaskId);
            final String _tmpSessionId;
            _tmpSessionId = _cursor.getString(_cursorIndexOfSessionId);
            final String _tmpLocalInputPath;
            _tmpLocalInputPath = _cursor.getString(_cursorIndexOfLocalInputPath);
            final long _tmpInputSizeBytes;
            _tmpInputSizeBytes = _cursor.getLong(_cursorIndexOfInputSizeBytes);
            final String _tmpInputSha256;
            _tmpInputSha256 = _cursor.getString(_cursorIndexOfInputSha256);
            final String _tmpTaskType;
            _tmpTaskType = _cursor.getString(_cursorIndexOfTaskType);
            final String _tmpState;
            _tmpState = _cursor.getString(_cursorIndexOfState);
            final String _tmpAssignedPeerId;
            if (_cursor.isNull(_cursorIndexOfAssignedPeerId)) {
              _tmpAssignedPeerId = null;
            } else {
              _tmpAssignedPeerId = _cursor.getString(_cursorIndexOfAssignedPeerId);
            }
            final int _tmpCurrentAttempt;
            _tmpCurrentAttempt = _cursor.getInt(_cursorIndexOfCurrentAttempt);
            final String _tmpCurrentAttemptId;
            if (_cursor.isNull(_cursorIndexOfCurrentAttemptId)) {
              _tmpCurrentAttemptId = null;
            } else {
              _tmpCurrentAttemptId = _cursor.getString(_cursorIndexOfCurrentAttemptId);
            }
            final long _tmpLeaseDeadlineMs;
            _tmpLeaseDeadlineMs = _cursor.getLong(_cursorIndexOfLeaseDeadlineMs);
            final String _tmpProgressStage;
            if (_cursor.isNull(_cursorIndexOfProgressStage)) {
              _tmpProgressStage = null;
            } else {
              _tmpProgressStage = _cursor.getString(_cursorIndexOfProgressStage);
            }
            final String _tmpFailureCode;
            if (_cursor.isNull(_cursorIndexOfFailureCode)) {
              _tmpFailureCode = null;
            } else {
              _tmpFailureCode = _cursor.getString(_cursorIndexOfFailureCode);
            }
            final String _tmpResultSha256;
            if (_cursor.isNull(_cursorIndexOfResultSha256)) {
              _tmpResultSha256 = null;
            } else {
              _tmpResultSha256 = _cursor.getString(_cursorIndexOfResultSha256);
            }
            final String _tmpResultText;
            if (_cursor.isNull(_cursorIndexOfResultText)) {
              _tmpResultText = null;
            } else {
              _tmpResultText = _cursor.getString(_cursorIndexOfResultText);
            }
            final long _tmpProcessingDurationMs;
            _tmpProcessingDurationMs = _cursor.getLong(_cursorIndexOfProcessingDurationMs);
            final long _tmpCreatedAt;
            _tmpCreatedAt = _cursor.getLong(_cursorIndexOfCreatedAt);
            final long _tmpUpdatedAt;
            _tmpUpdatedAt = _cursor.getLong(_cursorIndexOfUpdatedAt);
            final Long _tmpCompletedAt;
            if (_cursor.isNull(_cursorIndexOfCompletedAt)) {
              _tmpCompletedAt = null;
            } else {
              _tmpCompletedAt = _cursor.getLong(_cursorIndexOfCompletedAt);
            }
            _item = new TaskEntity(_tmpTaskId,_tmpSessionId,_tmpLocalInputPath,_tmpInputSizeBytes,_tmpInputSha256,_tmpTaskType,_tmpState,_tmpAssignedPeerId,_tmpCurrentAttempt,_tmpCurrentAttemptId,_tmpLeaseDeadlineMs,_tmpProgressStage,_tmpFailureCode,_tmpResultSha256,_tmpResultText,_tmpProcessingDurationMs,_tmpCreatedAt,_tmpUpdatedAt,_tmpCompletedAt);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Object getTasksByState(final String sessionId, final String state,
      final Continuation<? super List<TaskEntity>> $completion) {
    final String _sql = "SELECT * FROM tasks WHERE sessionId = ? AND state = ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 2);
    int _argIndex = 1;
    _statement.bindString(_argIndex, sessionId);
    _argIndex = 2;
    _statement.bindString(_argIndex, state);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<TaskEntity>>() {
      @Override
      @NonNull
      public List<TaskEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfTaskId = CursorUtil.getColumnIndexOrThrow(_cursor, "taskId");
          final int _cursorIndexOfSessionId = CursorUtil.getColumnIndexOrThrow(_cursor, "sessionId");
          final int _cursorIndexOfLocalInputPath = CursorUtil.getColumnIndexOrThrow(_cursor, "localInputPath");
          final int _cursorIndexOfInputSizeBytes = CursorUtil.getColumnIndexOrThrow(_cursor, "inputSizeBytes");
          final int _cursorIndexOfInputSha256 = CursorUtil.getColumnIndexOrThrow(_cursor, "inputSha256");
          final int _cursorIndexOfTaskType = CursorUtil.getColumnIndexOrThrow(_cursor, "taskType");
          final int _cursorIndexOfState = CursorUtil.getColumnIndexOrThrow(_cursor, "state");
          final int _cursorIndexOfAssignedPeerId = CursorUtil.getColumnIndexOrThrow(_cursor, "assignedPeerId");
          final int _cursorIndexOfCurrentAttempt = CursorUtil.getColumnIndexOrThrow(_cursor, "currentAttempt");
          final int _cursorIndexOfCurrentAttemptId = CursorUtil.getColumnIndexOrThrow(_cursor, "currentAttemptId");
          final int _cursorIndexOfLeaseDeadlineMs = CursorUtil.getColumnIndexOrThrow(_cursor, "leaseDeadlineMs");
          final int _cursorIndexOfProgressStage = CursorUtil.getColumnIndexOrThrow(_cursor, "progressStage");
          final int _cursorIndexOfFailureCode = CursorUtil.getColumnIndexOrThrow(_cursor, "failureCode");
          final int _cursorIndexOfResultSha256 = CursorUtil.getColumnIndexOrThrow(_cursor, "resultSha256");
          final int _cursorIndexOfResultText = CursorUtil.getColumnIndexOrThrow(_cursor, "resultText");
          final int _cursorIndexOfProcessingDurationMs = CursorUtil.getColumnIndexOrThrow(_cursor, "processingDurationMs");
          final int _cursorIndexOfCreatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "createdAt");
          final int _cursorIndexOfUpdatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "updatedAt");
          final int _cursorIndexOfCompletedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "completedAt");
          final List<TaskEntity> _result = new ArrayList<TaskEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final TaskEntity _item;
            final String _tmpTaskId;
            _tmpTaskId = _cursor.getString(_cursorIndexOfTaskId);
            final String _tmpSessionId;
            _tmpSessionId = _cursor.getString(_cursorIndexOfSessionId);
            final String _tmpLocalInputPath;
            _tmpLocalInputPath = _cursor.getString(_cursorIndexOfLocalInputPath);
            final long _tmpInputSizeBytes;
            _tmpInputSizeBytes = _cursor.getLong(_cursorIndexOfInputSizeBytes);
            final String _tmpInputSha256;
            _tmpInputSha256 = _cursor.getString(_cursorIndexOfInputSha256);
            final String _tmpTaskType;
            _tmpTaskType = _cursor.getString(_cursorIndexOfTaskType);
            final String _tmpState;
            _tmpState = _cursor.getString(_cursorIndexOfState);
            final String _tmpAssignedPeerId;
            if (_cursor.isNull(_cursorIndexOfAssignedPeerId)) {
              _tmpAssignedPeerId = null;
            } else {
              _tmpAssignedPeerId = _cursor.getString(_cursorIndexOfAssignedPeerId);
            }
            final int _tmpCurrentAttempt;
            _tmpCurrentAttempt = _cursor.getInt(_cursorIndexOfCurrentAttempt);
            final String _tmpCurrentAttemptId;
            if (_cursor.isNull(_cursorIndexOfCurrentAttemptId)) {
              _tmpCurrentAttemptId = null;
            } else {
              _tmpCurrentAttemptId = _cursor.getString(_cursorIndexOfCurrentAttemptId);
            }
            final long _tmpLeaseDeadlineMs;
            _tmpLeaseDeadlineMs = _cursor.getLong(_cursorIndexOfLeaseDeadlineMs);
            final String _tmpProgressStage;
            if (_cursor.isNull(_cursorIndexOfProgressStage)) {
              _tmpProgressStage = null;
            } else {
              _tmpProgressStage = _cursor.getString(_cursorIndexOfProgressStage);
            }
            final String _tmpFailureCode;
            if (_cursor.isNull(_cursorIndexOfFailureCode)) {
              _tmpFailureCode = null;
            } else {
              _tmpFailureCode = _cursor.getString(_cursorIndexOfFailureCode);
            }
            final String _tmpResultSha256;
            if (_cursor.isNull(_cursorIndexOfResultSha256)) {
              _tmpResultSha256 = null;
            } else {
              _tmpResultSha256 = _cursor.getString(_cursorIndexOfResultSha256);
            }
            final String _tmpResultText;
            if (_cursor.isNull(_cursorIndexOfResultText)) {
              _tmpResultText = null;
            } else {
              _tmpResultText = _cursor.getString(_cursorIndexOfResultText);
            }
            final long _tmpProcessingDurationMs;
            _tmpProcessingDurationMs = _cursor.getLong(_cursorIndexOfProcessingDurationMs);
            final long _tmpCreatedAt;
            _tmpCreatedAt = _cursor.getLong(_cursorIndexOfCreatedAt);
            final long _tmpUpdatedAt;
            _tmpUpdatedAt = _cursor.getLong(_cursorIndexOfUpdatedAt);
            final Long _tmpCompletedAt;
            if (_cursor.isNull(_cursorIndexOfCompletedAt)) {
              _tmpCompletedAt = null;
            } else {
              _tmpCompletedAt = _cursor.getLong(_cursorIndexOfCompletedAt);
            }
            _item = new TaskEntity(_tmpTaskId,_tmpSessionId,_tmpLocalInputPath,_tmpInputSizeBytes,_tmpInputSha256,_tmpTaskType,_tmpState,_tmpAssignedPeerId,_tmpCurrentAttempt,_tmpCurrentAttemptId,_tmpLeaseDeadlineMs,_tmpProgressStage,_tmpFailureCode,_tmpResultSha256,_tmpResultText,_tmpProcessingDurationMs,_tmpCreatedAt,_tmpUpdatedAt,_tmpCompletedAt);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Object getActiveTasks(final String sessionId,
      final Continuation<? super List<TaskEntity>> $completion) {
    final String _sql = "SELECT * FROM tasks WHERE sessionId = ? AND state IN ('QUEUED', 'OFFERED', 'ACCEPTED', 'RUNNING')";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, sessionId);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<TaskEntity>>() {
      @Override
      @NonNull
      public List<TaskEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfTaskId = CursorUtil.getColumnIndexOrThrow(_cursor, "taskId");
          final int _cursorIndexOfSessionId = CursorUtil.getColumnIndexOrThrow(_cursor, "sessionId");
          final int _cursorIndexOfLocalInputPath = CursorUtil.getColumnIndexOrThrow(_cursor, "localInputPath");
          final int _cursorIndexOfInputSizeBytes = CursorUtil.getColumnIndexOrThrow(_cursor, "inputSizeBytes");
          final int _cursorIndexOfInputSha256 = CursorUtil.getColumnIndexOrThrow(_cursor, "inputSha256");
          final int _cursorIndexOfTaskType = CursorUtil.getColumnIndexOrThrow(_cursor, "taskType");
          final int _cursorIndexOfState = CursorUtil.getColumnIndexOrThrow(_cursor, "state");
          final int _cursorIndexOfAssignedPeerId = CursorUtil.getColumnIndexOrThrow(_cursor, "assignedPeerId");
          final int _cursorIndexOfCurrentAttempt = CursorUtil.getColumnIndexOrThrow(_cursor, "currentAttempt");
          final int _cursorIndexOfCurrentAttemptId = CursorUtil.getColumnIndexOrThrow(_cursor, "currentAttemptId");
          final int _cursorIndexOfLeaseDeadlineMs = CursorUtil.getColumnIndexOrThrow(_cursor, "leaseDeadlineMs");
          final int _cursorIndexOfProgressStage = CursorUtil.getColumnIndexOrThrow(_cursor, "progressStage");
          final int _cursorIndexOfFailureCode = CursorUtil.getColumnIndexOrThrow(_cursor, "failureCode");
          final int _cursorIndexOfResultSha256 = CursorUtil.getColumnIndexOrThrow(_cursor, "resultSha256");
          final int _cursorIndexOfResultText = CursorUtil.getColumnIndexOrThrow(_cursor, "resultText");
          final int _cursorIndexOfProcessingDurationMs = CursorUtil.getColumnIndexOrThrow(_cursor, "processingDurationMs");
          final int _cursorIndexOfCreatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "createdAt");
          final int _cursorIndexOfUpdatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "updatedAt");
          final int _cursorIndexOfCompletedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "completedAt");
          final List<TaskEntity> _result = new ArrayList<TaskEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final TaskEntity _item;
            final String _tmpTaskId;
            _tmpTaskId = _cursor.getString(_cursorIndexOfTaskId);
            final String _tmpSessionId;
            _tmpSessionId = _cursor.getString(_cursorIndexOfSessionId);
            final String _tmpLocalInputPath;
            _tmpLocalInputPath = _cursor.getString(_cursorIndexOfLocalInputPath);
            final long _tmpInputSizeBytes;
            _tmpInputSizeBytes = _cursor.getLong(_cursorIndexOfInputSizeBytes);
            final String _tmpInputSha256;
            _tmpInputSha256 = _cursor.getString(_cursorIndexOfInputSha256);
            final String _tmpTaskType;
            _tmpTaskType = _cursor.getString(_cursorIndexOfTaskType);
            final String _tmpState;
            _tmpState = _cursor.getString(_cursorIndexOfState);
            final String _tmpAssignedPeerId;
            if (_cursor.isNull(_cursorIndexOfAssignedPeerId)) {
              _tmpAssignedPeerId = null;
            } else {
              _tmpAssignedPeerId = _cursor.getString(_cursorIndexOfAssignedPeerId);
            }
            final int _tmpCurrentAttempt;
            _tmpCurrentAttempt = _cursor.getInt(_cursorIndexOfCurrentAttempt);
            final String _tmpCurrentAttemptId;
            if (_cursor.isNull(_cursorIndexOfCurrentAttemptId)) {
              _tmpCurrentAttemptId = null;
            } else {
              _tmpCurrentAttemptId = _cursor.getString(_cursorIndexOfCurrentAttemptId);
            }
            final long _tmpLeaseDeadlineMs;
            _tmpLeaseDeadlineMs = _cursor.getLong(_cursorIndexOfLeaseDeadlineMs);
            final String _tmpProgressStage;
            if (_cursor.isNull(_cursorIndexOfProgressStage)) {
              _tmpProgressStage = null;
            } else {
              _tmpProgressStage = _cursor.getString(_cursorIndexOfProgressStage);
            }
            final String _tmpFailureCode;
            if (_cursor.isNull(_cursorIndexOfFailureCode)) {
              _tmpFailureCode = null;
            } else {
              _tmpFailureCode = _cursor.getString(_cursorIndexOfFailureCode);
            }
            final String _tmpResultSha256;
            if (_cursor.isNull(_cursorIndexOfResultSha256)) {
              _tmpResultSha256 = null;
            } else {
              _tmpResultSha256 = _cursor.getString(_cursorIndexOfResultSha256);
            }
            final String _tmpResultText;
            if (_cursor.isNull(_cursorIndexOfResultText)) {
              _tmpResultText = null;
            } else {
              _tmpResultText = _cursor.getString(_cursorIndexOfResultText);
            }
            final long _tmpProcessingDurationMs;
            _tmpProcessingDurationMs = _cursor.getLong(_cursorIndexOfProcessingDurationMs);
            final long _tmpCreatedAt;
            _tmpCreatedAt = _cursor.getLong(_cursorIndexOfCreatedAt);
            final long _tmpUpdatedAt;
            _tmpUpdatedAt = _cursor.getLong(_cursorIndexOfUpdatedAt);
            final Long _tmpCompletedAt;
            if (_cursor.isNull(_cursorIndexOfCompletedAt)) {
              _tmpCompletedAt = null;
            } else {
              _tmpCompletedAt = _cursor.getLong(_cursorIndexOfCompletedAt);
            }
            _item = new TaskEntity(_tmpTaskId,_tmpSessionId,_tmpLocalInputPath,_tmpInputSizeBytes,_tmpInputSha256,_tmpTaskType,_tmpState,_tmpAssignedPeerId,_tmpCurrentAttempt,_tmpCurrentAttemptId,_tmpLeaseDeadlineMs,_tmpProgressStage,_tmpFailureCode,_tmpResultSha256,_tmpResultText,_tmpProcessingDurationMs,_tmpCreatedAt,_tmpUpdatedAt,_tmpCompletedAt);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Object getInFlightCountForPeer(final String sessionId, final String peerId,
      final Continuation<? super Integer> $completion) {
    final String _sql = "SELECT COUNT(*) FROM tasks WHERE sessionId = ? AND assignedPeerId = ? AND state IN ('OFFERED', 'ACCEPTED', 'RUNNING')";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 2);
    int _argIndex = 1;
    _statement.bindString(_argIndex, sessionId);
    _argIndex = 2;
    _statement.bindString(_argIndex, peerId);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<Integer>() {
      @Override
      @NonNull
      public Integer call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final Integer _result;
          if (_cursor.moveToFirst()) {
            final int _tmp;
            _tmp = _cursor.getInt(0);
            _result = _tmp;
          } else {
            _result = 0;
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @NonNull
  public static List<Class<?>> getRequiredConverters() {
    return Collections.emptyList();
  }
}
