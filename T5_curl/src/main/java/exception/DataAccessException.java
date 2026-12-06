package exception;

import lombok.experimental.StandardException;

/** Непроверяемое исключение для ошибок доступа к базе данных. */
@StandardException
public class DataAccessException extends RuntimeException {
}
