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
public final class SessionDao_Impl implements SessionDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<SessionEntity> __insertionAdapterOfSessionEntity;

  private final EntityDeletionOrUpdateAdapter<SessionEntity> __updateAdapterOfSessionEntity;

  private final SharedSQLiteStatement __preparedStmtOfStopSession;

  private final SharedSQLiteStatement __preparedStmtOfClearAllSessions;

  public SessionDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfSessionEntity = new EntityInsertionAdapter<SessionEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `sessions` (`sessionId`,`role`,`state`,`protocolVersion`,`maxWorkers`,`includeCoordinatorAsWorker`,`createdAt`,`stoppedAt`) VALUES (?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final SessionEntity entity) {
        statement.bindString(1, entity.getSessionId());
        statement.bindString(2, entity.getRole());
        statement.bindString(3, entity.getState());
        statement.bindLong(4, entity.getProtocolVersion());
        statement.bindLong(5, entity.getMaxWorkers());
        final int _tmp = entity.getIncludeCoordinatorAsWorker() ? 1 : 0;
        statement.bindLong(6, _tmp);
        statement.bindLong(7, entity.getCreatedAt());
        if (entity.getStoppedAt() == null) {
          statement.bindNull(8);
        } else {
          statement.bindLong(8, entity.getStoppedAt());
        }
      }
    };
    this.__updateAdapterOfSessionEntity = new EntityDeletionOrUpdateAdapter<SessionEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "UPDATE OR ABORT `sessions` SET `sessionId` = ?,`role` = ?,`state` = ?,`protocolVersion` = ?,`maxWorkers` = ?,`includeCoordinatorAsWorker` = ?,`createdAt` = ?,`stoppedAt` = ? WHERE `sessionId` = ?";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final SessionEntity entity) {
        statement.bindString(1, entity.getSessionId());
        statement.bindString(2, entity.getRole());
        statement.bindString(3, entity.getState());
        statement.bindLong(4, entity.getProtocolVersion());
        statement.bindLong(5, entity.getMaxWorkers());
        final int _tmp = entity.getIncludeCoordinatorAsWorker() ? 1 : 0;
        statement.bindLong(6, _tmp);
        statement.bindLong(7, entity.getCreatedAt());
        if (entity.getStoppedAt() == null) {
          statement.bindNull(8);
        } else {
          statement.bindLong(8, entity.getStoppedAt());
        }
        statement.bindString(9, entity.getSessionId());
      }
    };
    this.__preparedStmtOfStopSession = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "UPDATE sessions SET state = 'STOPPED', stoppedAt = ? WHERE sessionId = ?";
        return _query;
      }
    };
    this.__preparedStmtOfClearAllSessions = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM sessions";
        return _query;
      }
    };
  }

  @Override
  public Object insertSession(final SessionEntity session,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfSessionEntity.insert(session);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object updateSession(final SessionEntity session,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __updateAdapterOfSessionEntity.handle(session);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object stopSession(final String sessionId, final long nowMs,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfStopSession.acquire();
        int _argIndex = 1;
        _stmt.bindLong(_argIndex, nowMs);
        _argIndex = 2;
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
          __preparedStmtOfStopSession.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object clearAllSessions(final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfClearAllSessions.acquire();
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
          __preparedStmtOfClearAllSessions.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object getSessionById(final String sessionId,
      final Continuation<? super SessionEntity> $completion) {
    final String _sql = "SELECT * FROM sessions WHERE sessionId = ? LIMIT 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, sessionId);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<SessionEntity>() {
      @Override
      @Nullable
      public SessionEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfSessionId = CursorUtil.getColumnIndexOrThrow(_cursor, "sessionId");
          final int _cursorIndexOfRole = CursorUtil.getColumnIndexOrThrow(_cursor, "role");
          final int _cursorIndexOfState = CursorUtil.getColumnIndexOrThrow(_cursor, "state");
          final int _cursorIndexOfProtocolVersion = CursorUtil.getColumnIndexOrThrow(_cursor, "protocolVersion");
          final int _cursorIndexOfMaxWorkers = CursorUtil.getColumnIndexOrThrow(_cursor, "maxWorkers");
          final int _cursorIndexOfIncludeCoordinatorAsWorker = CursorUtil.getColumnIndexOrThrow(_cursor, "includeCoordinatorAsWorker");
          final int _cursorIndexOfCreatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "createdAt");
          final int _cursorIndexOfStoppedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "stoppedAt");
          final SessionEntity _result;
          if (_cursor.moveToFirst()) {
            final String _tmpSessionId;
            _tmpSessionId = _cursor.getString(_cursorIndexOfSessionId);
            final String _tmpRole;
            _tmpRole = _cursor.getString(_cursorIndexOfRole);
            final String _tmpState;
            _tmpState = _cursor.getString(_cursorIndexOfState);
            final int _tmpProtocolVersion;
            _tmpProtocolVersion = _cursor.getInt(_cursorIndexOfProtocolVersion);
            final int _tmpMaxWorkers;
            _tmpMaxWorkers = _cursor.getInt(_cursorIndexOfMaxWorkers);
            final boolean _tmpIncludeCoordinatorAsWorker;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfIncludeCoordinatorAsWorker);
            _tmpIncludeCoordinatorAsWorker = _tmp != 0;
            final long _tmpCreatedAt;
            _tmpCreatedAt = _cursor.getLong(_cursorIndexOfCreatedAt);
            final Long _tmpStoppedAt;
            if (_cursor.isNull(_cursorIndexOfStoppedAt)) {
              _tmpStoppedAt = null;
            } else {
              _tmpStoppedAt = _cursor.getLong(_cursorIndexOfStoppedAt);
            }
            _result = new SessionEntity(_tmpSessionId,_tmpRole,_tmpState,_tmpProtocolVersion,_tmpMaxWorkers,_tmpIncludeCoordinatorAsWorker,_tmpCreatedAt,_tmpStoppedAt);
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
  public Flow<List<SessionEntity>> getAllSessions() {
    final String _sql = "SELECT * FROM sessions ORDER BY createdAt DESC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"sessions"}, new Callable<List<SessionEntity>>() {
      @Override
      @NonNull
      public List<SessionEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfSessionId = CursorUtil.getColumnIndexOrThrow(_cursor, "sessionId");
          final int _cursorIndexOfRole = CursorUtil.getColumnIndexOrThrow(_cursor, "role");
          final int _cursorIndexOfState = CursorUtil.getColumnIndexOrThrow(_cursor, "state");
          final int _cursorIndexOfProtocolVersion = CursorUtil.getColumnIndexOrThrow(_cursor, "protocolVersion");
          final int _cursorIndexOfMaxWorkers = CursorUtil.getColumnIndexOrThrow(_cursor, "maxWorkers");
          final int _cursorIndexOfIncludeCoordinatorAsWorker = CursorUtil.getColumnIndexOrThrow(_cursor, "includeCoordinatorAsWorker");
          final int _cursorIndexOfCreatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "createdAt");
          final int _cursorIndexOfStoppedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "stoppedAt");
          final List<SessionEntity> _result = new ArrayList<SessionEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final SessionEntity _item;
            final String _tmpSessionId;
            _tmpSessionId = _cursor.getString(_cursorIndexOfSessionId);
            final String _tmpRole;
            _tmpRole = _cursor.getString(_cursorIndexOfRole);
            final String _tmpState;
            _tmpState = _cursor.getString(_cursorIndexOfState);
            final int _tmpProtocolVersion;
            _tmpProtocolVersion = _cursor.getInt(_cursorIndexOfProtocolVersion);
            final int _tmpMaxWorkers;
            _tmpMaxWorkers = _cursor.getInt(_cursorIndexOfMaxWorkers);
            final boolean _tmpIncludeCoordinatorAsWorker;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfIncludeCoordinatorAsWorker);
            _tmpIncludeCoordinatorAsWorker = _tmp != 0;
            final long _tmpCreatedAt;
            _tmpCreatedAt = _cursor.getLong(_cursorIndexOfCreatedAt);
            final Long _tmpStoppedAt;
            if (_cursor.isNull(_cursorIndexOfStoppedAt)) {
              _tmpStoppedAt = null;
            } else {
              _tmpStoppedAt = _cursor.getLong(_cursorIndexOfStoppedAt);
            }
            _item = new SessionEntity(_tmpSessionId,_tmpRole,_tmpState,_tmpProtocolVersion,_tmpMaxWorkers,_tmpIncludeCoordinatorAsWorker,_tmpCreatedAt,_tmpStoppedAt);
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
  public Object getActiveSession(final Continuation<? super SessionEntity> $completion) {
    final String _sql = "SELECT * FROM sessions WHERE state = 'ACTIVE' LIMIT 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<SessionEntity>() {
      @Override
      @Nullable
      public SessionEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfSessionId = CursorUtil.getColumnIndexOrThrow(_cursor, "sessionId");
          final int _cursorIndexOfRole = CursorUtil.getColumnIndexOrThrow(_cursor, "role");
          final int _cursorIndexOfState = CursorUtil.getColumnIndexOrThrow(_cursor, "state");
          final int _cursorIndexOfProtocolVersion = CursorUtil.getColumnIndexOrThrow(_cursor, "protocolVersion");
          final int _cursorIndexOfMaxWorkers = CursorUtil.getColumnIndexOrThrow(_cursor, "maxWorkers");
          final int _cursorIndexOfIncludeCoordinatorAsWorker = CursorUtil.getColumnIndexOrThrow(_cursor, "includeCoordinatorAsWorker");
          final int _cursorIndexOfCreatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "createdAt");
          final int _cursorIndexOfStoppedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "stoppedAt");
          final SessionEntity _result;
          if (_cursor.moveToFirst()) {
            final String _tmpSessionId;
            _tmpSessionId = _cursor.getString(_cursorIndexOfSessionId);
            final String _tmpRole;
            _tmpRole = _cursor.getString(_cursorIndexOfRole);
            final String _tmpState;
            _tmpState = _cursor.getString(_cursorIndexOfState);
            final int _tmpProtocolVersion;
            _tmpProtocolVersion = _cursor.getInt(_cursorIndexOfProtocolVersion);
            final int _tmpMaxWorkers;
            _tmpMaxWorkers = _cursor.getInt(_cursorIndexOfMaxWorkers);
            final boolean _tmpIncludeCoordinatorAsWorker;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfIncludeCoordinatorAsWorker);
            _tmpIncludeCoordinatorAsWorker = _tmp != 0;
            final long _tmpCreatedAt;
            _tmpCreatedAt = _cursor.getLong(_cursorIndexOfCreatedAt);
            final Long _tmpStoppedAt;
            if (_cursor.isNull(_cursorIndexOfStoppedAt)) {
              _tmpStoppedAt = null;
            } else {
              _tmpStoppedAt = _cursor.getLong(_cursorIndexOfStoppedAt);
            }
            _result = new SessionEntity(_tmpSessionId,_tmpRole,_tmpState,_tmpProtocolVersion,_tmpMaxWorkers,_tmpIncludeCoordinatorAsWorker,_tmpCreatedAt,_tmpStoppedAt);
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

  @NonNull
  public static List<Class<?>> getRequiredConverters() {
    return Collections.emptyList();
  }
}
