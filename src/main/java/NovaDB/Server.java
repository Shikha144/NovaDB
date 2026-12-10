package novadb;

import novadb.common.Database;
import novadb.transport.server.ServerBootStrap;

/**
 * @Author happysnaker
 * @Date 2022/12/6
 * @Email happysnaker@foxmail.com
 */
public class Server {

    public static void main(String[] args) throws InterruptedException {
        Database.run();

        ServerBootStrap.start("127.0.0.1", 2048);
    }
}

