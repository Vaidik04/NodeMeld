package org.swarmos.data.local;

import android.database.Cursor;
import androidx.annotation.NonNull;
import androidx.room.CoroutinesRoom;
import androidx.room.EntityInsertionAdapter;
import androidx.room.RoomDatabase;
import androidx.room.RoomSQLiteQuery;
import androidx.room.SharedSQLiteStatement;
import androidx.room.util.CursorUtil;
import androidx.room.util.DBUtil;
import androidx.sqlite.db.SupportSQLiteStatement;
import java.lang.Class;
import java.lang.Double;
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
public final class BenchmarkDao_Impl implements BenchmarkDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<BenchmarkRunEntity> __insertionAdapterOfBenchmarkRunEntity;

  private final SharedSQLiteStatement __preparedStmtOfClearAllBenchmarks;

  public BenchmarkDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfBenchmarkRunEntity = new EntityInsertionAdapter<BenchmarkRunEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `benchmarks` (`runId`,`timestamp`,`mode`,`datasetCount`,`totalBytes`,`peerCount`,`durationMs`,`successCount`,`failureCount`,`retryCount`,`speedupRatio`,`throughputTasksPerSec`,`conditions`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final BenchmarkRunEntity entity) {
        statement.bindString(1, entity.getRunId());
        statement.bindLong(2, entity.getTimestamp());
        statement.bindString(3, entity.getMode());
        statement.bindLong(4, entity.getDatasetCount());
        statement.bindLong(5, entity.getTotalBytes());
        statement.bindLong(6, entity.getPeerCount());
        statement.bindLong(7, entity.getDurationMs());
        statement.bindLong(8, entity.getSuccessCount());
        statement.bindLong(9, entity.getFailureCount());
        statement.bindLong(10, entity.getRetryCount());
        if (entity.getSpeedupRatio() == null) {
          statement.bindNull(11);
        } else {
          statement.bindDouble(11, entity.getSpeedupRatio());
        }
        statement.bindDouble(12, entity.getThroughputTasksPerSec());
        statement.bindString(13, entity.getConditions());
      }
    };
    this.__preparedStmtOfClearAllBenchmarks = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM benchmarks";
        return _query;
      }
    };
  }

  @Override
  public Object insertBenchmark(final BenchmarkRunEntity benchmark,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfBenchmarkRunEntity.insert(benchmark);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object clearAllBenchmarks(final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfClearAllBenchmarks.acquire();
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
          __preparedStmtOfClearAllBenchmarks.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<BenchmarkRunEntity>> getAllBenchmarks() {
    final String _sql = "SELECT * FROM benchmarks ORDER BY timestamp DESC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"benchmarks"}, new Callable<List<BenchmarkRunEntity>>() {
      @Override
      @NonNull
      public List<BenchmarkRunEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfRunId = CursorUtil.getColumnIndexOrThrow(_cursor, "runId");
          final int _cursorIndexOfTimestamp = CursorUtil.getColumnIndexOrThrow(_cursor, "timestamp");
          final int _cursorIndexOfMode = CursorUtil.getColumnIndexOrThrow(_cursor, "mode");
          final int _cursorIndexOfDatasetCount = CursorUtil.getColumnIndexOrThrow(_cursor, "datasetCount");
          final int _cursorIndexOfTotalBytes = CursorUtil.getColumnIndexOrThrow(_cursor, "totalBytes");
          final int _cursorIndexOfPeerCount = CursorUtil.getColumnIndexOrThrow(_cursor, "peerCount");
          final int _cursorIndexOfDurationMs = CursorUtil.getColumnIndexOrThrow(_cursor, "durationMs");
          final int _cursorIndexOfSuccessCount = CursorUtil.getColumnIndexOrThrow(_cursor, "successCount");
          final int _cursorIndexOfFailureCount = CursorUtil.getColumnIndexOrThrow(_cursor, "failureCount");
          final int _cursorIndexOfRetryCount = CursorUtil.getColumnIndexOrThrow(_cursor, "retryCount");
          final int _cursorIndexOfSpeedupRatio = CursorUtil.getColumnIndexOrThrow(_cursor, "speedupRatio");
          final int _cursorIndexOfThroughputTasksPerSec = CursorUtil.getColumnIndexOrThrow(_cursor, "throughputTasksPerSec");
          final int _cursorIndexOfConditions = CursorUtil.getColumnIndexOrThrow(_cursor, "conditions");
          final List<BenchmarkRunEntity> _result = new ArrayList<BenchmarkRunEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final BenchmarkRunEntity _item;
            final String _tmpRunId;
            _tmpRunId = _cursor.getString(_cursorIndexOfRunId);
            final long _tmpTimestamp;
            _tmpTimestamp = _cursor.getLong(_cursorIndexOfTimestamp);
            final String _tmpMode;
            _tmpMode = _cursor.getString(_cursorIndexOfMode);
            final int _tmpDatasetCount;
            _tmpDatasetCount = _cursor.getInt(_cursorIndexOfDatasetCount);
            final long _tmpTotalBytes;
            _tmpTotalBytes = _cursor.getLong(_cursorIndexOfTotalBytes);
            final int _tmpPeerCount;
            _tmpPeerCount = _cursor.getInt(_cursorIndexOfPeerCount);
            final long _tmpDurationMs;
            _tmpDurationMs = _cursor.getLong(_cursorIndexOfDurationMs);
            final int _tmpSuccessCount;
            _tmpSuccessCount = _cursor.getInt(_cursorIndexOfSuccessCount);
            final int _tmpFailureCount;
            _tmpFailureCount = _cursor.getInt(_cursorIndexOfFailureCount);
            final int _tmpRetryCount;
            _tmpRetryCount = _cursor.getInt(_cursorIndexOfRetryCount);
            final Double _tmpSpeedupRatio;
            if (_cursor.isNull(_cursorIndexOfSpeedupRatio)) {
              _tmpSpeedupRatio = null;
            } else {
              _tmpSpeedupRatio = _cursor.getDouble(_cursorIndexOfSpeedupRatio);
            }
            final double _tmpThroughputTasksPerSec;
            _tmpThroughputTasksPerSec = _cursor.getDouble(_cursorIndexOfThroughputTasksPerSec);
            final String _tmpConditions;
            _tmpConditions = _cursor.getString(_cursorIndexOfConditions);
            _item = new BenchmarkRunEntity(_tmpRunId,_tmpTimestamp,_tmpMode,_tmpDatasetCount,_tmpTotalBytes,_tmpPeerCount,_tmpDurationMs,_tmpSuccessCount,_tmpFailureCount,_tmpRetryCount,_tmpSpeedupRatio,_tmpThroughputTasksPerSec,_tmpConditions);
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
