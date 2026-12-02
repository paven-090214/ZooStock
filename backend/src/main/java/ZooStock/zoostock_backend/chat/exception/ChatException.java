package ZooStock.zoostock_backend.chat.exception;

import ZooStock.zoostock_backend.global.exception.GeneralException;

public class ChatException extends GeneralException {
    public ChatException(ChatErrorCode chatErrorCode) {
        super(chatErrorCode);
    }
}
