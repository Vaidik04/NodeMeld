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
public final class PeerDao_Impl implements PeerDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<PeerEntity> __insertionAdapterOfPeerEntity;

  private final SharedSQLiteStatement __preparedStmtOfDeletePeersForSession;

  private final SharedSQLiteStatement __preparedStmtOfClearAllPeers;

  public PeerDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfPeerEntity = new EntityInsertionAdapter<PeerEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `peers` (`peerId`,`sessionId`,`alias`,`connectionState`,`capabilitiesJson`,`appVersion`,`protocolVersion`,`connectedAt`,`disconnectedAt`,`lastSafeErrorCode`) VALUES (?,?,?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final PeerEntity entity) {
        statement.bindString(1, entity.getPeerId());
        statement.bindString(2, entity.getSessionId());
        statement.bindString(3, entity.getAlias());
        statement.bindString(4, entity.getConnectionState());
        statement.bindString(5, entity.getCapabilitiesJson());
        if (entity.getAppVersion() == null) {
          statement.bindNull(6);
        } else {
          statement.bindString(6, entity.getAppVersion());
        }
        statement.bindLong(7, entity.getProtocolVersion());
        statement.bindLong(8, entity.getConnectedAt());
        if (entity.getDisconnectedAt() == null) {
          statement.bindNull(9);
        } else {
          statement.bindLong(9, entity.getDisconnectedAt());
        }
        if (entity.getLastSafeErrorCode() == null) {
          statement.bindNull(10);
        } else {
          statement.bindString(10, entity.getLastSafeErrorCode());
        }
      }
    };
    this.__preparedStmtOfDeletePeersForSession = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM peers WHERE sessionId = ?";
        return _query;
      }
    };
    this.__preparedStmtOfClearAllPeers = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM peers";
        return _query;
      }
    };
  }

  @Override
  public Object insertOrUpdatePeer(final PeerEntity peer,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfPeerEntity.insert(peer);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object deletePeersForSession(final String sessionId,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDeletePeersForSession.acquire();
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
          __preparedStmtOfDeletePeersForSession.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object clearAllPeers(final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfClearAllPeers.acquire();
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
          __preparedStmtOfClearAllPeers.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<PeerEntity>> getPeersForSession(final String sessionId) {
    final String _sql = "SELECT * FROM peers WHERE sessionId = ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, sessionId);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"peers"}, new Callable<List<PeerEntity>>() {
      @Override
      @NonNull
      public List<PeerEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfPeerId = CursorUtil.getColumnIndexOrThrow(_cursor, "peerId");
          final int _cursorIndexOfSessionId = CursorUtil.getColumnIndexOrThrow(_cursor, "sessionId");
          final int _cursorIndexOfAlias = CursorUtil.getColumnIndexOrThrow(_cursor, "alias");
          final int _cursorIndexOfConnectionState = CursorUtil.getColumnIndexOrThrow(_cursor, "connectionState");
          final int _cursorIndexOfCapabilitiesJson = CursorUtil.getColumnIndexOrThrow(_cursor, "capabilitiesJson");
          final int _cursorIndexOfAppVersion = CursorUtil.getColumnIndexOrThrow(_cursor, "appVersion");
          final int _cursorIndexOfProtocolVersion = CursorUtil.getColumnIndexOrThrow(_cursor, "protocolVersion");
          final int _cursorIndexOfConnectedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "connectedAt");
          final int _cursorIndexOfDisconnectedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "disconnectedAt");
          final int _cursorIndexOfLastSafeErrorCode = CursorUtil.getColumnIndexOrThrow(_cursor, "lastSafeErrorCode");
          final List<PeerEntity> _result = new ArrayList<PeerEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final PeerEntity _item;
            final String _tmpPeerId;
            _tmpPeerId = _cursor.getString(_cursorIndexOfPeerId);
            final String _tmpSessionId;
            _tmpSessionId = _cursor.getString(_cursorIndexOfSessionId);
            final String _tmpAlias;
            _tmpAlias = _cursor.getString(_cursorIndexOfAlias);
            final String _tmpConnectionState;
            _tmpConnectionState = _cursor.getString(_cursorIndexOfConnectionState);
            final String _tmpCapabilitiesJson;
            _tmpCapabilitiesJson = _cursor.getString(_cursorIndexOfCapabilitiesJson);
            final String _tmpAppVersion;
            if (_cursor.isNull(_cursorIndexOfAppVersion)) {
              _tmpAppVersion = null;
            } else {
              _tmpAppVersion = _cursor.getString(_cursorIndexOfAppVersion);
            }
            final int _tmpProtocolVersion;
            _tmpProtocolVersion = _cursor.getInt(_cursorIndexOfProtocolVersion);
            final long _tmpConnectedAt;
            _tmpConnectedAt = _cursor.getLong(_cursorIndexOfConnectedAt);
            final Long _tmpDisconnectedAt;
            if (_cursor.isNull(_cursorIndexOfDisconnectedAt)) {
              _tmpDisconnectedAt = null;
            } else {
              _tmpDisconnectedAt = _cursor.getLong(_cursorIndexOfDisconnectedAt);
            }
            final String _tmpLastSafeErrorCode;
            if (_cursor.isNull(_cursorIndexOfLastSafeErrorCode)) {
              _tmpLastSafeErrorCode = null;
            } else {
              _tmpLastSafeErrorCode = _cursor.getString(_cursorIndexOfLastSafeErrorCode);
            }
            _item = new PeerEntity(_tmpPeerId,_tmpSessionId,_tmpAlias,_tmpConnectionState,_tmpCapabilitiesJson,_tmpAppVersion,_tmpProtocolVersion,_tmpConnectedAt,_tmpDisconnectedAt,_tmpLastSafeErrorCode);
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
  public Object getPeersForSessionOnce(final String sessionId,
      final Continuation<? super List<PeerEntity>> $completion) {
    final String _sql = "SELECT * FROM peers WHERE sessionId = ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, sessionId);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<PeerEntity>>() {
      @Override
      @NonNull
      public List<PeerEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfPeerId = CursorUtil.getColumnIndexOrThrow(_cursor, "peerId");
          final int _cursorIndexOfSessionId = CursorUtil.getColumnIndexOrThrow(_cursor, "sessionId");
          final int _cursorIndexOfAlias = CursorUtil.getColumnIndexOrThrow(_cursor, "alias");
          final int _cursorIndexOfConnectionState = CursorUtil.getColumnIndexOrThrow(_cursor, "connectionState");
          final int _cursorIndexOfCapabilitiesJson = CursorUtil.getColumnIndexOrThrow(_cursor, "capabilitiesJson");
          final int _cursorIndexOfAppVersion = CursorUtil.getColumnIndexOrThrow(_cursor, "appVersion");
          final int _cursorIndexOfProtocolVersion = CursorUtil.getColumnIndexOrThrow(_cursor, "protocolVersion");
          final int _cursorIndexOfConnectedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "connectedAt");
          final int _cursorIndexOfDisconnectedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "disconnectedAt");
          final int _cursorIndexOfLastSafeErrorCode = CursorUtil.getColumnIndexOrThrow(_cursor, "lastSafeErrorCode");
          final List<PeerEntity> _result = new ArrayList<PeerEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final PeerEntity _item;
            final String _tmpPeerId;
            _tmpPeerId = _cursor.getString(_cursorIndexOfPeerId);
            final String _tmpSessionId;
            _tmpSessionId = _cursor.getString(_cursorIndexOfSessionId);
            final String _tmpAlias;
            _tmpAlias = _cursor.getString(_cursorIndexOfAlias);
            final String _tmpConnectionState;
            _tmpConnectionState = _cursor.getString(_cursorIndexOfConnectionState);
            final String _tmpCapabilitiesJson;
            _tmpCapabilitiesJson = _cursor.getString(_cursorIndexOfCapabilitiesJson);
            final String _tmpAppVersion;
            if (_cursor.isNull(_cursorIndexOfAppVersion)) {
              _tmpAppVersion = null;
            } else {
              _tmpAppVersion = _cursor.getString(_cursorIndexOfAppVersion);
            }
            final int _tmpProtocolVersion;
            _tmpProtocolVersion = _cursor.getInt(_cursorIndexOfProtocolVersion);
            final long _tmpConnectedAt;
            _tmpConnectedAt = _cursor.getLong(_cursorIndexOfConnectedAt);
            final Long _tmpDisconnectedAt;
            if (_cursor.isNull(_cursorIndexOfDisconnectedAt)) {
              _tmpDisconnectedAt = null;
            } else {
              _tmpDisconnectedAt = _cursor.getLong(_cursorIndexOfDisconnectedAt);
            }
            final String _tmpLastSafeErrorCode;
            if (_cursor.isNull(_cursorIndexOfLastSafeErrorCode)) {
              _tmpLastSafeErrorCode = null;
            } else {
              _tmpLastSafeErrorCode = _cursor.getString(_cursorIndexOfLastSafeErrorCode);
            }
            _item = new PeerEntity(_tmpPeerId,_tmpSessionId,_tmpAlias,_tmpConnectionState,_tmpCapabilitiesJson,_tmpAppVersion,_tmpProtocolVersion,_tmpConnectedAt,_tmpDisconnectedAt,_tmpLastSafeErrorCode);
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
  public Object getPeerById(final String peerId,
      final Continuation<? super PeerEntity> $completion) {
    final String _sql = "SELECT * FROM peers WHERE peerId = ? LIMIT 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, peerId);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<PeerEntity>() {
      @Override
      @Nullable
      public PeerEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfPeerId = CursorUtil.getColumnIndexOrThrow(_cursor, "peerId");
          final int _cursorIndexOfSessionId = CursorUtil.getColumnIndexOrThrow(_cursor, "sessionId");
          final int _cursorIndexOfAlias = CursorUtil.getColumnIndexOrThrow(_cursor, "alias");
          final int _cursorIndexOfConnectionState = CursorUtil.getColumnIndexOrThrow(_cursor, "connectionState");
          final int _cursorIndexOfCapabilitiesJson = CursorUtil.getColumnIndexOrThrow(_cursor, "capabilitiesJson");
          final int _cursorIndexOfAppVersion = CursorUtil.getColumnIndexOrThrow(_cursor, "appVersion");
          final int _cursorIndexOfProtocolVersion = CursorUtil.getColumnIndexOrThrow(_cursor, "protocolVersion");
          final int _cursorIndexOfConnectedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "connectedAt");
          final int _cursorIndexOfDisconnectedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "disconnectedAt");
          final int _cursorIndexOfLastSafeErrorCode = CursorUtil.getColumnIndexOrThrow(_cursor, "lastSafeErrorCode");
          final PeerEntity _result;
          if (_cursor.moveToFirst()) {
            final String _tmpPeerId;
            _tmpPeerId = _cursor.getString(_cursorIndexOfPeerId);
            final String _tmpSessionId;
            _tmpSessionId = _cursor.getString(_cursorIndexOfSessionId);
            final String _tmpAlias;
            _tmpAlias = _cursor.getString(_cursorIndexOfAlias);
            final String _tmpConnectionState;
            _tmpConnectionState = _cursor.getString(_cursorIndexOfConnectionState);
            final String _tmpCapabilitiesJson;
            _tmpCapabilitiesJson = _cursor.getString(_cursorIndexOfCapabilitiesJson);
            final String _tmpAppVersion;
            if (_cursor.isNull(_cursorIndexOfAppVersion)) {
              _tmpAppVersion = null;
            } else {
              _tmpAppVersion = _cursor.getString(_cursorIndexOfAppVersion);
            }
            final int _tmpProtocolVersion;
            _tmpProtocolVersion = _cursor.getInt(_cursorIndexOfProtocolVersion);
            final long _tmpConnectedAt;
            _tmpConnectedAt = _cursor.getLong(_cursorIndexOfConnectedAt);
            final Long _tmpDisconnectedAt;
            if (_cursor.isNull(_cursorIndexOfDisconnectedAt)) {
              _tmpDisconnectedAt = null;
            } else {
              _tmpDisconnectedAt = _cursor.getLong(_cursorIndexOfDisconnectedAt);
            }
            final String _tmpLastSafeErrorCode;
            if (_cursor.isNull(_cursorIndexOfLastSafeErrorCode)) {
              _tmpLastSafeErrorCode = null;
            } else {
              _tmpLastSafeErrorCode = _cursor.getString(_cursorIndexOfLastSafeErrorCode);
            }
            _result = new PeerEntity(_tmpPeerId,_tmpSessionId,_tmpAlias,_tmpConnectionState,_tmpCapabilitiesJson,_tmpAppVersion,_tmpProtocolVersion,_tmpConnectedAt,_tmpDisconnectedAt,_tmpLastSafeErrorCode);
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
