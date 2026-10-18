package org.swarmos.data.local;

import android.database.Cursor;
import android.os.CancellationSignal;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.CoroutinesRoom;
import androidx.room.EntityInsertionAdapter;
import androidx.room.RoomDatabase;
import androidx.room.RoomSQLiteQuery;
import androidx.room.SharedSQLiteStatement;
import androidx.room.util.CursorUtil;
import androidx.room.util.DBUtil;
import androidx.sqlite.db.SupportSQLiteStatement;
import java.lang.Class;
import java.lang.Exception;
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
public final class ResultDao_Impl implements ResultDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<ResultEntity> __insertionAdapterOfResultEntity;

  private final SharedSQLiteStatement __preparedStmtOfDeleteResult;

  private final SharedSQLiteStatement __preparedStmtOfClearAllResults;

  public ResultDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfResultEntity = new EntityInsertionAdapter<ResultEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR ABORT INTO `results` (`resultId`,`taskId`,`attemptId`,`executorVersion`,`scriptUsed`,`text`,`inputSha256`,`outputSha256`,`outputSizeBytes`,`processingDurationMs`,`sourcePeerId`,`acceptedAt`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final ResultEntity entity) {
        statement.bindString(1, entity.getResultId());
        statement.bindString(2, entity.getTaskId());
        statement.bindString(3, entity.getAttemptId());
        statement.bindString(4, entity.getExecutorVersion());
        statement.bindString(5, entity.getScriptUsed());
        statement.bindString(6, entity.getText());
        statement.bindString(7, entity.getInputSha256());
        statement.bindString(8, entity.getOutputSha256());
        statement.bindLong(9, entity.getOutputSizeBytes());
        statement.bindLong(10, entity.getProcessingDurationMs());
        statement.bindString(11, entity.getSourcePeerId());
        statement.bindLong(12, entity.getAcceptedAt());
      }
    };
    this.__preparedStmtOfDeleteResult = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM results WHERE resultId = ?";
        return _query;
      }
    };
    this.__preparedStmtOfClearAllResults = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM results";
        return _query;
      }
    };
  }

  @Override
  public Object insertResult(final ResultEntity result,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfResultEntity.insert(result);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteResult(final String resultId, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDeleteResult.acquire();
        int _argIndex = 1;
        _stmt.bindString(_argIndex, resultId);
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
          __preparedStmtOfDeleteResult.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object clearAllResults(final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfClearAllResults.acquire();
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
          __preparedStmtOfClearAllResults.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object getResultByTaskId(final String taskId,
      final Continuation<? super ResultEntity> $completion) {
    final String _sql = "SELECT * FROM results WHERE taskId = ? LIMIT 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, taskId);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<ResultEntity>() {
      @Override
      @Nullable
      public ResultEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfResultId = CursorUtil.getColumnIndexOrThrow(_cursor, "resultId");
          final int _cursorIndexOfTaskId = CursorUtil.getColumnIndexOrThrow(_cursor, "taskId");
          final int _cursorIndexOfAttemptId = CursorUtil.getColumnIndexOrThrow(_cursor, "attemptId");
          final int _cursorIndexOfExecutorVersion = CursorUtil.getColumnIndexOrThrow(_cursor, "executorVersion");
          final int _cursorIndexOfScriptUsed = CursorUtil.getColumnIndexOrThrow(_cursor, "scriptUsed");
          final int _cursorIndexOfText = CursorUtil.getColumnIndexOrThrow(_cursor, "text");
          final int _cursorIndexOfInputSha256 = CursorUtil.getColumnIndexOrThrow(_cursor, "inputSha256");
          final int _cursorIndexOfOutputSha256 = CursorUtil.getColumnIndexOrThrow(_cursor, "outputSha256");
          final int _cursorIndexOfOutputSizeBytes = CursorUtil.getColumnIndexOrThrow(_cursor, "outputSizeBytes");
          final int _cursorIndexOfProcessingDurationMs = CursorUtil.getColumnIndexOrThrow(_cursor, "processingDurationMs");
          final int _cursorIndexOfSourcePeerId = CursorUtil.getColumnIndexOrThrow(_cursor, "sourcePeerId");
          final int _cursorIndexOfAcceptedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "acceptedAt");
          final ResultEntity _result;
          if (_cursor.moveToFirst()) {
            final String _tmpResultId;
            _tmpResultId = _cursor.getString(_cursorIndexOfResultId);
            final String _tmpTaskId;
            _tmpTaskId = _cursor.getString(_cursorIndexOfTaskId);
            final String _tmpAttemptId;
            _tmpAttemptId = _cursor.getString(_cursorIndexOfAttemptId);
            final String _tmpExecutorVersion;
            _tmpExecutorVersion = _cursor.getString(_cursorIndexOfExecutorVersion);
            final String _tmpScriptUsed;
            _tmpScriptUsed = _cursor.getString(_cursorIndexOfScriptUsed);
            final String _tmpText;
            _tmpText = _cursor.getString(_cursorIndexOfText);
            final String _tmpInputSha256;
            _tmpInputSha256 = _cursor.getString(_cursorIndexOfInputSha256);
            final String _tmpOutputSha256;
            _tmpOutputSha256 = _cursor.getString(_cursorIndexOfOutputSha256);
            final long _tmpOutputSizeBytes;
            _tmpOutputSizeBytes = _cursor.getLong(_cursorIndexOfOutputSizeBytes);
            final long _tmpProcessingDurationMs;
            _tmpProcessingDurationMs = _cursor.getLong(_cursorIndexOfProcessingDurationMs);
            final String _tmpSourcePeerId;
            _tmpSourcePeerId = _cursor.getString(_cursorIndexOfSourcePeerId);
            final long _tmpAcceptedAt;
            _tmpAcceptedAt = _cursor.getLong(_cursorIndexOfAcceptedAt);
            _result = new ResultEntity(_tmpResultId,_tmpTaskId,_tmpAttemptId,_tmpExecutorVersion,_tmpScriptUsed,_tmpText,_tmpInputSha256,_tmpOutputSha256,_tmpOutputSizeBytes,_tmpProcessingDurationMs,_tmpSourcePeerId,_tmpAcceptedAt);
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
  public Flow<List<ResultEntity>> getAllResults() {
    final String _sql = "SELECT * FROM results ORDER BY acceptedAt DESC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"results"}, new Callable<List<ResultEntity>>() {
      @Override
      @NonNull
      public List<ResultEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfResultId = CursorUtil.getColumnIndexOrThrow(_cursor, "resultId");
          final int _cursorIndexOfTaskId = CursorUtil.getColumnIndexOrThrow(_cursor, "taskId");
          final int _cursorIndexOfAttemptId = CursorUtil.getColumnIndexOrThrow(_cursor, "attemptId");
          final int _cursorIndexOfExecutorVersion = CursorUtil.getColumnIndexOrThrow(_cursor, "executorVersion");
          final int _cursorIndexOfScriptUsed = CursorUtil.getColumnIndexOrThrow(_cursor, "scriptUsed");
          final int _cursorIndexOfText = CursorUtil.getColumnIndexOrThrow(_cursor, "text");
          final int _cursorIndexOfInputSha256 = CursorUtil.getColumnIndexOrThrow(_cursor, "inputSha256");
          final int _cursorIndexOfOutputSha256 = CursorUtil.getColumnIndexOrThrow(_cursor, "outputSha256");
          final int _cursorIndexOfOutputSizeBytes = CursorUtil.getColumnIndexOrThrow(_cursor, "outputSizeBytes");
          final int _cursorIndexOfProcessingDurationMs = CursorUtil.getColumnIndexOrThrow(_cursor, "processingDurationMs");
          final int _cursorIndexOfSourcePeerId = CursorUtil.getColumnIndexOrThrow(_cursor, "sourcePeerId");
          final int _cursorIndexOfAcceptedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "acceptedAt");
          final List<ResultEntity> _result = new ArrayList<ResultEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final ResultEntity _item;
            final String _tmpResultId;
            _tmpResultId = _cursor.getString(_cursorIndexOfResultId);
            final String _tmpTaskId;
            _tmpTaskId = _cursor.getString(_cursorIndexOfTaskId);
            final String _tmpAttemptId;
            _tmpAttemptId = _cursor.getString(_cursorIndexOfAttemptId);
            final String _tmpExecutorVersion;
            _tmpExecutorVersion = _cursor.getString(_cursorIndexOfExecutorVersion);
            final String _tmpScriptUsed;
            _tmpScriptUsed = _cursor.getString(_cursorIndexOfScriptUsed);
            final String _tmpText;
            _tmpText = _cursor.getString(_cursorIndexOfText);
            final String _tmpInputSha256;
            _tmpInputSha256 = _cursor.getString(_cursorIndexOfInputSha256);
            final String _tmpOutputSha256;
            _tmpOutputSha256 = _cursor.getString(_cursorIndexOfOutputSha256);
            final long _tmpOutputSizeBytes;
            _tmpOutputSizeBytes = _cursor.getLong(_cursorIndexOfOutputSizeBytes);
            final long _tmpProcessingDurationMs;
            _tmpProcessingDurationMs = _cursor.getLong(_cursorIndexOfProcessingDurationMs);
            final String _tmpSourcePeerId;
            _tmpSourcePeerId = _cursor.getString(_cursorIndexOfSourcePeerId);
            final long _tmpAcceptedAt;
            _tmpAcceptedAt = _cursor.getLong(_cursorIndexOfAcceptedAt);
            _item = new ResultEntity(_tmpResultId,_tmpTaskId,_tmpAttemptId,_tmpExecutorVersion,_tmpScriptUsed,_tmpText,_tmpInputSha256,_tmpOutputSha256,_tmpOutputSizeBytes,_tmpProcessingDurationMs,_tmpSourcePeerId,_tmpAcceptedAt);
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
  public Flow<List<ResultEntity>> searchResults(final String query) {
    final String _sql = "SELECT * FROM results WHERE text LIKE '%' || ? || '%' ORDER BY acceptedAt DESC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, query);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"results"}, new Callable<List<ResultEntity>>() {
      @Override
      @NonNull
      public List<ResultEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfResultId = CursorUtil.getColumnIndexOrThrow(_cursor, "resultId");
          final int _cursorIndexOfTaskId = CursorUtil.getColumnIndexOrThrow(_cursor, "taskId");
          final int _cursorIndexOfAttemptId = CursorUtil.getColumnIndexOrThrow(_cursor, "attemptId");
          final int _cursorIndexOfExecutorVersion = CursorUtil.getColumnIndexOrThrow(_cursor, "executorVersion");
          final int _cursorIndexOfScriptUsed = CursorUtil.getColumnIndexOrThrow(_cursor, "scriptUsed");
          final int _cursorIndexOfText = CursorUtil.getColumnIndexOrThrow(_cursor, "text");
          final int _cursorIndexOfInputSha256 = CursorUtil.getColumnIndexOrThrow(_cursor, "inputSha256");
          final int _cursorIndexOfOutputSha256 = CursorUtil.getColumnIndexOrThrow(_cursor, "outputSha256");
          final int _cursorIndexOfOutputSizeBytes = CursorUtil.getColumnIndexOrThrow(_cursor, "outputSizeBytes");
          final int _cursorIndexOfProcessingDurationMs = CursorUtil.getColumnIndexOrThrow(_cursor, "processingDurationMs");
          final int _cursorIndexOfSourcePeerId = CursorUtil.getColumnIndexOrThrow(_cursor, "sourcePeerId");
          final int _cursorIndexOfAcceptedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "acceptedAt");
          final List<ResultEntity> _result = new ArrayList<ResultEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final ResultEntity _item;
            final String _tmpResultId;
            _tmpResultId = _cursor.getString(_cursorIndexOfResultId);
            final String _tmpTaskId;
            _tmpTaskId = _cursor.getString(_cursorIndexOfTaskId);
            final String _tmpAttemptId;
            _tmpAttemptId = _cursor.getString(_cursorIndexOfAttemptId);
            final String _tmpExecutorVersion;
            _tmpExecutorVersion = _cursor.getString(_cursorIndexOfExecutorVersion);
            final String _tmpScriptUsed;
            _tmpScriptUsed = _cursor.getString(_cursorIndexOfScriptUsed);
            final String _tmpText;
            _tmpText = _cursor.getString(_cursorIndexOfText);
            final String _tmpInputSha256;
            _tmpInputSha256 = _cursor.getString(_cursorIndexOfInputSha256);
            final String _tmpOutputSha256;
            _tmpOutputSha256 = _cursor.getString(_cursorIndexOfOutputSha256);
            final long _tmpOutputSizeBytes;
            _tmpOutputSizeBytes = _cursor.getLong(_cursorIndexOfOutputSizeBytes);
            final long _tmpProcessingDurationMs;
            _tmpProcessingDurationMs = _cursor.getLong(_cursorIndexOfProcessingDurationMs);
            final String _tmpSourcePeerId;
            _tmpSourcePeerId = _cursor.getString(_cursorIndexOfSourcePeerId);
            final long _tmpAcceptedAt;
            _tmpAcceptedAt = _cursor.getLong(_cursorIndexOfAcceptedAt);
            _item = new ResultEntity(_tmpResultId,_tmpTaskId,_tmpAttemptId,_tmpExecutorVersion,_tmpScriptUsed,_tmpText,_tmpInputSha256,_tmpOutputSha256,_tmpOutputSizeBytes,_tmpProcessingDurationMs,_tmpSourcePeerId,_tmpAcceptedAt);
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

  @NonNull
  public static List<Class<?>> getRequiredConverters() {
    return Collections.emptyList();
  }
}
