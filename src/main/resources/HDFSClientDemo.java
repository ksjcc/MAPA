import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.*;
import java.io.IOException;

public class HDFSClientDemo {
    public static void main(String[] args) throws IOException {
        Configuration conf = new Configuration();
        conf.set("fs.defaultFS", "hdfs://localhost:9000");
        FileSystem fs = FileSystem.get(conf);
        Path path = new Path("/user/hadoop/api_test.txt");
        FSDataOutputStream outputStream = fs.create(path, true);
        outputStream.write("Hello HDFS Java API".getBytes());
        outputStream.close();
        FileStatus fileStatus = fs.getFileStatus(path);
        System.out.println("文件路径: " + fileStatus.getPath());
        System.out.println("文件长度: " + fileStatus.getLen());
        System.out.println("副本数: " + fileStatus.getReplication());
        FSDataInputStream inputStream = fs.open(path);
        byte[] buffer = new byte[1024];
        int readLen = inputStream.read(buffer);
        System.out.println("读取到的内容: " + new String(buffer, 0, readLen));
        inputStream.close();
        Path dirPath = new Path("/user/hadoop");
        FileStatus[] listStatus = fs.listStatus(dirPath);
        for (FileStatus status : listStatus) {
            System.out.println(status.getPath().getName() + " - 是否目录: " + status.isDirectory());
        }
        boolean deleted = fs.delete(path, true);
        System.out.println("删除文件是否成功: " + deleted);
        fs.close();
    }
}