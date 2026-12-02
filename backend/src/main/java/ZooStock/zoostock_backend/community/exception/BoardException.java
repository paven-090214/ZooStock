package ZooStock.zoostock_backend.community.exception;

import ZooStock.zoostock_backend.global.exception.GeneralException;

public class BoardException extends GeneralException {
    public BoardException(BoardErrorCode boardErrorCode) {
        super(boardErrorCode);
    }
}
