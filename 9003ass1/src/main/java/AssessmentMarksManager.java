import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import java.io.*;
import java.util.*;

// 评估项目枚举（不变）
enum Assessment {
    ASSIGNMENT1("Assignment 1", 0.125),
    MID_EXAM("Mid-semester Exam", 0.10),
    QUIZ("Quiz", 0.05),
    ASSIGNMENT2("Assignment 2", 0.225),
    FINAL_EXAM("Final Exam", 0.50);

    private final String name;
    private final double weight;

    Assessment(String name, double weight) {
        this.name = name;
        this.weight = weight;
    }

    public String getName() { return name; }
    public double getWeight() { return weight; }

    public static Assessment getByName(String name) {
        for (Assessment a : values()) {
            if (a.name.equals(name)) return a;
        }
        return null;
    }
}

// 成绩记录类：需实现Serializable接口，才能被序列化保存到文件
class MarkRecord implements Serializable {
    private String sid;
    private Assessment assessment;
    private double mark;
    private long timestamp;

    public MarkRecord(String sid, Assessment assessment, double mark) {
        this.sid = sid;
        this.assessment = assessment;
        this.mark = mark;
        this.timestamp = System.currentTimeMillis();
    }

    // Getter方法（不变）
    public String getSid() { return sid; }
    public Assessment getAssessment() { return assessment; }
    public double getMark() { return mark; }
    public long getTimestamp() { return timestamp; }
}

// 成绩管理系统主类（新增数据持久化方法）
public class AssessmentMarksManager {
    private static final int BUFFER_SIZE = 100;
    private List<MarkRecord> recordBuffer;
    private int bufferIndex = 0;
    // 本地数据文件路径（可自定义，如Windows："C:/COMP9003_marks.data"；Mac："/Users/你的用户名/Desktop/COMP9003_marks.data"）
    // 直接保存在用户根目录（一定有权限，路径更简单）
    private static final String DATA_FILE_PATH = System.getProperty("user.home") + "/COMP9003_marks.data";

    // 构造方法：启动时读取本地数据
    public AssessmentMarksManager() {
        recordBuffer = loadDataFromFile(); // 程序启动时加载历史数据
        if (recordBuffer == null) { // 若文件不存在或读取失败，初始化空集合
            recordBuffer = new ArrayList<>(BUFFER_SIZE);
        }
    }

    // 新增：从本地文件读取数据（反序列化）
    @SuppressWarnings("unchecked")
    private List<MarkRecord> loadDataFromFile() {
        File file = new File(DATA_FILE_PATH);
        if (!file.exists()) {
            System.out.println("未找到历史数据文件，将创建新数据文件");
            return null;
        }

        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(file))) {
            Object data = ois.readObject();
            if (data instanceof List<?>) {
                return (List<MarkRecord>) data;
            }
        } catch (IOException | ClassNotFoundException e) {
            System.out.println("读取历史数据失败：" + e.getMessage());
        }
        return null;
    }

    // 新增：将数据保存到本地文件（序列化）
    private void saveDataToFile() {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(DATA_FILE_PATH))) {
            oos.writeObject(recordBuffer); // 保存所有成绩记录
            System.out.println("成绩数据已保存到本地文件：" + DATA_FILE_PATH);
        } catch (IOException e) {
            System.out.println("保存数据失败：" + e.getMessage());
        }
    }

    // 1. 添加/更新成绩（不变）
    public void addOrUpdateMark(String sid, String assessmentName, double mark) {
        if (mark < 0 || mark > 100) {
            System.out.println("成绩无效！请输入0-100之间的数值。");
            return;
        }

        Assessment assessment = Assessment.getByName(assessmentName);
        if (assessment == null) {
            System.out.println("评估项目不存在！");
            return;
        }

        MarkRecord newRecord = new MarkRecord(sid, assessment, mark);
        if (recordBuffer.size() < BUFFER_SIZE) {
            recordBuffer.add(newRecord);
        } else {
            recordBuffer.set(bufferIndex, newRecord);
            bufferIndex = (bufferIndex + 1) % BUFFER_SIZE;
        }
        saveDataToFile(); // 新增：添加后立即保存到文件
        System.out.println("成绩添加/更新成功！");
    }

    // 2. 按学生查看成绩（不变）
    public void viewMarksByStudent(String sid) {
        Map<Assessment, MarkRecord> latestRecords = new HashMap<>();
        for (MarkRecord record : recordBuffer) {
            if (record.getSid().equals(sid)) {
                Assessment ass = record.getAssessment();
                if (!latestRecords.containsKey(ass) ||
                        record.getTimestamp() > latestRecords.get(ass).getTimestamp()) {
                    latestRecords.put(ass, record);
                }
            }
        }

        if (latestRecords.isEmpty()) {
            System.out.println("未找到该学生的成绩记录！");
            return;
        }

        System.out.println("\n学生ID: " + sid + " 的成绩记录：");
        for (Map.Entry<Assessment, MarkRecord> entry : latestRecords.entrySet()) {
            MarkRecord r = entry.getValue();
            System.out.printf("%-20s 成绩：%.1f\n", r.getAssessment().getName(), r.getMark());
        }
    }

    // 3. 计算加权最终成绩（不变）
    public void calculateFinalResult(String sid) {
        Map<Assessment, Double> latestMarks = new HashMap<>();
        for (MarkRecord record : recordBuffer) {
            if (record.getSid().equals(sid)) {
                Assessment ass = record.getAssessment();
                if (!latestMarks.containsKey(ass) ||
                        record.getTimestamp() > getRecordTimestamp(sid, ass)) {
                    latestMarks.put(ass, record.getMark());
                }
            }
        }

        if (!latestMarks.containsKey(Assessment.FINAL_EXAM)) {
            System.out.println("未找到该学生的期末考试成绩，无法计算最终结果！");
            return;
        }

        double weightedTotal = 0.0;
        for (Map.Entry<Assessment, Double> entry : latestMarks.entrySet()) {
            weightedTotal += entry.getValue() * entry.getKey().getWeight();
        }

        double finalMark;
        String result;
        double finalExamMark = latestMarks.get(Assessment.FINAL_EXAM);

        if (finalExamMark < 40 || weightedTotal < 50) {
            finalMark = Math.min(weightedTotal, 45);
            result = "Fail (FL)";
        } else {
            finalMark = weightedTotal;
            if (finalMark >= 85) result = "Pass (HD)";
            else if (finalMark >= 75) result = "Pass (D)";
            else if (finalMark >= 65) result = "Pass (CR)";
            else result = "Pass (PS)";
        }

        System.out.println("\n学生ID: " + sid + " 最终成绩结果：");
        System.out.printf("加权总成绩：%.1f | 最终成绩：%.1f | 结果：%s\n", weightedTotal, finalMark, result);
    }

    // 辅助方法：获取最新记录时间戳（不变）
    private long getRecordTimestamp(String sid, Assessment ass) {
        long maxTime = 0;
        for (MarkRecord r : recordBuffer) {
            if (r.getSid().equals(sid) && r.getAssessment() == ass) {
                maxTime = Math.max(maxTime, r.getTimestamp());
            }
        }
        return maxTime;
    }

    // 4. 查看所有记录平均成绩（不变）
    public void viewAllRecordsAverage() {
        if (recordBuffer.isEmpty()) {
            System.out.println("暂无成绩记录！");
            return;
        }

        double sum = 0.0;
        for (MarkRecord r : recordBuffer) {
            sum += r.getMark();
        }
        double average = sum / recordBuffer.size();
        System.out.printf("\n所有成绩记录的未加权平均值：%.2f\n", average);
    }

    // 5. 查看最近5条记录（不变）
    public void viewAllRecords() {
        if (recordBuffer.isEmpty()) {
            System.out.println("暂无成绩记录！");
            return;
        }

        System.out.println("\n最近5条成绩记录：");
        int start = Math.max(0, recordBuffer.size() - 5);
        for (int i = start; i < recordBuffer.size(); i++) {
            MarkRecord r = recordBuffer.get(i);
            System.out.printf("记录%d: 学生ID=%s, 评估项目=%s, 成绩=%.1f\n",
                    i + 1, r.getSid(), r.getAssessment().getName(), r.getMark());
        }
    }

    // 6. 生成Excel（不变）
    public void exportToExcel(String filePath) {
        if (recordBuffer.isEmpty()) {
            System.out.println("暂无成绩记录，无法生成Excel！");
            return;
        }

        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet("COMP9003成绩记录");

        Row headerRow = sheet.createRow(0);
        String[] headers = {"序号", "学生ID", "评估项目", "成绩", "记录时间"};
        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
        }

        for (int i = 0; i < recordBuffer.size(); i++) {
            MarkRecord r = recordBuffer.get(i);
            Row dataRow = sheet.createRow(i + 1);
            dataRow.createCell(0).setCellValue(i + 1);
            dataRow.createCell(1).setCellValue(r.getSid());
            dataRow.createCell(2).setCellValue(r.getAssessment().getName());
            dataRow.createCell(3).setCellValue(r.getMark());
            dataRow.createCell(4).setCellValue(new Date(r.getTimestamp()).toString());
        }

        for (int i = 0; i < headers.length; i++) {
            sheet.autoSizeColumn(i);
        }

        try (FileOutputStream outputStream = new FileOutputStream(filePath)) {
            workbook.write(outputStream);
            System.out.println("Excel表格已生成：" + filePath);
        } catch (IOException e) {
            System.out.println("生成Excel失败：" + e.getMessage());
        } finally {
            try {
                workbook.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    // 菜单交互（退出时新增保存数据）
    public void showMenu() {
        Scanner scanner = new Scanner(System.in);
        while (true) {
            System.out.println("\n===== COMP9003成绩管理系统 =====");
            System.out.println("1. 添加/更新成绩");
            System.out.println("2. 按学生查看成绩");
            System.out.println("3. 计算最终成绩及结果");
            System.out.println("4. 查看所有记录平均成绩");
            System.out.println("5. 查看最近5条记录");
            System.out.println("6. 导出成绩到Excel");
            System.out.println("7. 退出");
            System.out.print("请选择操作（1-7）：");

            int choice;
            try {
                choice = scanner.nextInt();
                scanner.nextLine();
            } catch (InputMismatchException e) {
                System.out.println("输入无效，请输入1-7的数字！");
                scanner.nextLine(); // 清空无效输入
                continue;
            }

            switch (choice) {
                case 1:
                    System.out.print("输入学生ID：");
                    String sid = scanner.nextLine();
                    System.out.println("评估项目列表：");
                    for (Assessment a : Assessment.values()) {
                        System.out.println("- " + a.getName());
                    }
                    System.out.print("输入评估项目名称：");
                    String assName = scanner.nextLine();
                    System.out.print("输入成绩（0-100）：");
                    double mark;
                    try {
                        mark = scanner.nextDouble();
                    } catch (InputMismatchException e) {
                        System.out.println("成绩无效，请输入数字！");
                        scanner.nextLine();
                        break;
                    }
                    addOrUpdateMark(sid, assName, mark);
                    break;
                case 2:
                    System.out.print("输入学生ID：");
                    String viewSid = scanner.nextLine();
                    viewMarksByStudent(viewSid);
                    break;
                case 3:
                    System.out.print("输入学生ID：");
                    String calcSid = scanner.nextLine();
                    calculateFinalResult(calcSid);
                    break;
                case 4:
                    viewAllRecordsAverage();
                    break;
                case 5:
                    viewAllRecords();
                    break;
                case 6:
                    System.out.print("输入Excel保存路径（如：/Users/dkpc/Desktop/test.xlsx）：");
                    String filePath = scanner.nextLine();
                    exportToExcel(filePath);
                    break;
                case 7:
                    saveDataToFile(); // 新增：退出时保存所有数据
                    System.out.println("系统退出，再见！");
                    scanner.close();
                    return;
                default:
                    System.out.println("无效选择，请重新输入！");
            }
        }
    }

    public static void main(String[] args) {
        AssessmentMarksManager manager = new AssessmentMarksManager();
        manager.showMenu();
    }
}