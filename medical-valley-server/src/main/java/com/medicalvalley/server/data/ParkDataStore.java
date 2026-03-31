package com.medicalvalley.server.data;

import com.medicalvalley.server.modules.admin.AdminItem;
import com.medicalvalley.server.modules.apply.ApplyItem;
import com.medicalvalley.server.modules.contract.ContractItem;
import com.medicalvalley.server.modules.enterprise.EnterpriseItem;
import com.medicalvalley.server.modules.feedback.FeedbackItem;
import com.medicalvalley.server.modules.notice.NoticeItem;
import com.medicalvalley.server.modules.parking.ParkingSpaceItem;
import com.medicalvalley.server.modules.repair.RepairItem;
import com.medicalvalley.server.modules.space.SpaceItem;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ParkDataStore {

    private final List<EnterpriseItem> enterprises = List.of(
        new EnterpriseItem(1, "华润医药科技", "生物医药", "200-500人", 3, "张经理", "138****2341", "active", "2024-03-15"),
        new EnterpriseItem(2, "康瑞医疗器械", "医疗器械", "50-200人", 2, "李总监", "139****8762", "active", "2024-06-20"),
        new EnterpriseItem(3, "诺华生物制药", "生物医药", "500人以上", 4, "王总", "137****4532", "active", "2023-11-08"),
        new EnterpriseItem(4, "中科医疗信息", "医疗信息化", "50-200人", 2, "刘经理", "136****9871", "pending", "2025-01-10"),
        new EnterpriseItem(5, "蓝海健康产业", "健康管理", "50人以下", 1, "陈总", "135****2349", "active", "2024-09-25"),
        new EnterpriseItem(6, "瑞康医学检验", "医学检验", "200-500人", 3, "赵经理", "133****7623", "expired", "2022-06-18"),
        new EnterpriseItem(7, "天佑医疗设备", "医疗设备", "50-200人", 2, "周总监", "132****4587", "active", "2024-01-30"),
        new EnterpriseItem(8, "恒瑞医药研发", "医药研发", "500人以上", 4, "吴总", "131****8791", "active", "2023-08-12"),
        new EnterpriseItem(9, "金域医学检验", "医学检验", "200-500人", 3, "孙总", "130****6512", "active", "2024-02-28"),
        new EnterpriseItem(10, "微医医疗科技", "医疗信息化", "50人以下", 1, "周经理", "158****7392", "pending", "2025-02-05")
    );

    private final List<SpaceItem> spaces = List.of(
        new SpaceItem(1, "SP001", "A栋101室", "A栋 1层 101室", "A栋", 1, 120, 30, "available", null),
        new SpaceItem(2, "SP002", "B栋205室", "B栋 2层 205室", "B栋", 2, 85, 20, "reserved", "华润医药科技"),
        new SpaceItem(3, "SP003", "会议中心A厅", "综合楼 1层 A厅", "综合楼", 1, 300, 150, "in-use", "康瑞医疗器械"),
        new SpaceItem(4, "SP004", "A栋301室", "A栋 3层 301室", "A栋", 3, 200, 40, "available", null),
        new SpaceItem(5, "SP005", "B栋301室", "B栋 3层 301室", "B栋", 3, 150, 50, "reserved", "诺华生物制药"),
        new SpaceItem(6, "SP006", "A栋201室", "A栋 2层 201室", "A栋", 2, 500, 200, "maintenance", null),
        new SpaceItem(7, "SP007", "B栋501室", "B栋 5层 501室", "B栋", 5, 95, 25, "available", null),
        new SpaceItem(8, "SP008", "综合楼B厅", "综合楼 1层 B厅", "综合楼", 1, 200, 80, "in-use", "中科医疗信息"),
        new SpaceItem(9, "SP009", "A栋102室", "A栋 1层 102室", "A栋", 1, 110, 28, "available", null),
        new SpaceItem(10, "SP010", "综合楼活动中心", "综合楼 2层 活动中心", "综合楼", 2, 450, 180, "reserved", "蓝海健康产业")
    );

    private final List<ApplyItem> applies = List.of(
        new ApplyItem(1, "SQ202603001", "华润医药科技", "张经理", "138****2341", "2026-03-15", "approved", null),
        new ApplyItem(2, "SQ202603002", "康瑞医疗器械", "李总监", "139****8762", "2026-03-16", "pending", null),
        new ApplyItem(3, "SQ202603003", "诺华生物制药", "王总", "137****4532", "2026-03-17", "processing", null),
        new ApplyItem(4, "SQ202603004", "中科医疗信息", "刘经理", "136****9871", "2026-03-18", "pending", null),
        new ApplyItem(5, "SQ202603005", "蓝海健康产业", "陈总", "135****2349", "2026-03-19", "rejected", "资质材料不完整"),
        new ApplyItem(6, "SQ202603006", "瑞康医学检验", "赵经理", "133****7623", "2026-03-20", "approved", null),
        new ApplyItem(7, "SQ202603007", "天佑医疗设备", "周总监", "132****4587", "2026-03-21", "processing", null),
        new ApplyItem(8, "SQ202603008", "恒瑞医药研发", "吴总", "131****8791", "2026-03-22", "approved", null),
        new ApplyItem(9, "SQ202603009", "康源生物技术", "孙经理", "130****3456", "2026-03-23", "pending", null),
        new ApplyItem(10, "SQ202603010", "华大基因检测", "郑总", "129****7890", "2026-03-24", "rejected", "场地不符合要求")
    );

    private final List<ContractItem> contracts = List.of(
        new ContractItem(1, "CT-2024-0001", "华润医药科技", "lease", "2024-01-15", "2025-01-14", "active", 1200000),
        new ContractItem(2, "CT-2024-0002", "康瑞医疗器械", "service", "2024-03-20", "2026-03-30", "expiring", 580000),
        new ContractItem(3, "CT-2024-0003", "诺华生物制药", "management", "2023-11-08", "2024-11-07", "expired", 850000),
        new ContractItem(4, "CT-2024-0004", "中科医疗信息", "service", "2025-01-10", "2026-01-09", "active", 420000),
        new ContractItem(5, "CT-2024-0005", "蓝海健康产业", "lease", "2024-09-25", "2025-09-24", "active", 680000),
        new ContractItem(6, "CT-2023-0006", "瑞康医学检验", "other", "2022-06-18", "2023-06-17", "expired", 350000),
        new ContractItem(7, "CT-2024-0007", "天佑医疗设备", "lease", "2024-01-30", "2026-03-28", "expiring", 920000),
        new ContractItem(8, "CT-2024-0008", "恒瑞医药研发", "service", "2023-08-12", "2024-08-11", "expired", 760000),
        new ContractItem(9, "CT-2024-0009", "华润医药科技", "service", "2024-06-01", "2026-04-15", "active", 540000),
        new ContractItem(10, "CT-2024-0010", "康瑞医疗器械", "management", "2024-02-15", "2026-03-29", "expiring", 380000)
    );

    private final List<ParkingSpaceItem> parkingSpaces = List.of(
        new ParkingSpaceItem(1, "A001", "A区-1层-001", "京A·12345", "华润医药科技", "张经理", "occupied", "2026-03-27 08:30:22"),
        new ParkingSpaceItem(2, "A002", "A区-1层-002", "京B·67890", "康瑞医疗器械", "李总监", "occupied", "2026-03-27 09:15:10"),
        new ParkingSpaceItem(3, "A003", "A区-1层-003", "-", "-", "-", "idle", "-"),
        new ParkingSpaceItem(4, "A004", "A区-1层-004", "-", "-", "-", "reserved", "-"),
        new ParkingSpaceItem(5, "B001", "B区-1层-001", "京C·11223", "诺华生物制药", "王总", "occupied", "2026-03-26 14:20:45"),
        new ParkingSpaceItem(6, "B002", "B区-1层-002", "京D·44556", "-", "临时车辆", "occupied", "2026-03-27 10:05:33"),
        new ParkingSpaceItem(7, "B003", "B区-1层-003", "-", "-", "-", "idle", "-"),
        new ParkingSpaceItem(8, "B004", "B区-1层-004", "京E·77889", "中科医疗信息", "刘经理", "occupied", "2026-03-27 07:45:18"),
        new ParkingSpaceItem(9, "C001", "C区-2层-001", "-", "-", "-", "idle", "-"),
        new ParkingSpaceItem(10, "C002", "C区-2层-002", "-", "-", "-", "reserved", "-"),
        new ParkingSpaceItem(11, "C003", "C区-2层-003", "京F·99001", "蓝海健康产业", "陈总", "occupied", "2026-03-25 16:30:00"),
        new ParkingSpaceItem(12, "C004", "C区-2层-004", "-", "-", "-", "idle", "-")
    );

    private final List<RepairItem> repairs = List.of(
        new RepairItem(1, "BX20260301001", "water", "3号楼2层卫生间水龙头漏水，请尽快安排维修", "张先生", "138****2341", "2026-03-27 09:15", "pending", null, 0),
        new RepairItem(2, "BX20260301002", "ac", "5号楼会议室空调制冷效果不佳，温度无法下降", "李女士", "139****8762", "2026-03-27 10:30", "processing", "王师傅", 60),
        new RepairItem(3, "BX20260301003", "fire", "地下车库消防指示灯故障，需要更换", "赵经理", "137****4532", "2026-03-26 14:20", "timeout", null, 0),
        new RepairItem(4, "BX20260301004", "access", "1号楼门禁刷卡器无法识别卡片", "刘先生", "136****9871", "2026-03-27 11:45", "completed", "张师傅", 100),
        new RepairItem(5, "BX20260301005", "water", "2号楼电梯旁水管破裂，存在安全隐患", "陈总", "135****2349", "2026-03-27 08:00", "processing", "李师傅", 30),
        new RepairItem(6, "BX20260301006", "ac", "员工宿舍空调无法启动", "周女士", "132****4587", "2026-03-27 13:30", "pending", null, 0),
        new RepairItem(7, "BX20260301007", "fire", "3层走廊灭火器压力不足，需要充气", "吴经理", "131****8791", "2026-03-26 16:00", "completed", "王师傅", 100),
        new RepairItem(8, "BX20260301008", "access", "停车场道闸识别异常，车辆无法通行", "郑先生", "130****3456", "2026-03-27 15:20", "processing", "赵师傅", 80),
        new RepairItem(9, "BX20260301009", "water", "员工餐厅厨房下水道堵塞", "孙先生", "133****7621", "2026-03-27 16:45", "pending", null, 0),
        new RepairItem(10, "BX20260301010", "fire", "4号楼消防广播系统无声音", "钱经理", "134****9087", "2026-03-27 17:30", "timeout", null, 0)
    );

    private final List<NoticeItem> notices = List.of(
        new NoticeItem(1, "关于园区2026年春节期间放假安排的通知", "park", "园区各企业单位：现将2026年春节期间放假安排通知如下，2月15日至2月21日放假调休，共7天。请各企业提前做好工作安排。", "published", "2026-02-10 09:30", "2026-02-10", "园区管理处", 1256),
        new NoticeItem(2, "园区企业年会活动报名通知", "activity", "为加强园区企业间的交流与合作，现举办2026年园区企业年会活动，诚邀各企业代表参加。", "published", "2026-02-05 14:20", "2026-02-05", "园区运营部", 892),
        new NoticeItem(3, "系统升级维护公告", "system", "尊敬的用户：为提升系统性能，计划于3月5日凌晨进行系统升级，届时服务将暂时不可用。", "published", "2026-03-01 16:45", "2026-03-01", "技术支持部", 567),
        new NoticeItem(4, "春季消防安全提示", "tips", "春季天干物燥，请各企业注意用火用电安全，定期检查消防设施，确保安全通道畅通。", "published", "2026-03-10 10:00", "2026-03-10", "安全管理处", 423),
        new NoticeItem(5, "园区健身中心开放通知", "tips", "为丰富园区企业员工的业余生活，园区健身中心即日起正式开放，欢迎各位员工前来锻炼。", "published", "2026-03-15 11:30", "2026-03-15", "园区服务部", 734),
        new NoticeItem(6, "第一季度园区企业交流会邀请函", "activity", "诚挚邀请各企业代表参加2026年第一季度园区企业交流会，共谋发展，合作共赢。", "published", "2026-03-20 15:00", "2026-03-20", "园区运营部", 1089),
        new NoticeItem(7, "关于开展2026年高新技术企业认定工作的通知", "park", "根据市科技局工作安排，现开展2026年高新技术企业认定工作，请符合条件的企业积极申报。", "published", "2026-03-18 08:00", "2026-03-18", "园区管理处", 456),
        new NoticeItem(8, "园区食堂新菜品上线通知", "tips", "园区食堂本月新推出多款健康养生菜品，欢迎广大员工品尝，提供意见反馈。", "published", "2026-03-22 12:00", "2026-03-22", "园区服务部", 289),
        new NoticeItem(9, "网络安全意识培训通知", "system", "为提升园区企业网络安全防护能力，将于3月25日组织网络安全意识在线培训。", "published", "2026-03-23 09:00", "2026-03-23", "技术支持部", 178),
        new NoticeItem(10, "园区下周停电通知", "park", "因供电局线路检修，园区将于3月27日8:00-18:00停电，请各企业提前做好准备。", "published", "2026-03-26 08:30", "2026-03-26", "园区管理处", 345)
    );

    private final List<AdminItem> admins = List.of(
        new AdminItem(1, "admin001", "张明", "super", "园区运营中心", "138****2341", "2026-03-27 09:23", "enabled"),
        new AdminItem(2, "admin002", "李华", "park", "园区运营中心", "139****8762", "2026-03-27 08:15", "enabled"),
        new AdminItem(3, "admin003", "王芳", "property", "物业管理处", "137****4532", "2026-03-26 18:42", "enabled"),
        new AdminItem(4, "admin004", "刘强", "park", "园区运营中心", "136****9871", "2026-03-27 10:05", "enabled"),
        new AdminItem(5, "admin005", "陈静", "property", "物业管理处", "135****2349", "2026-03-25 16:30", "disabled"),
        new AdminItem(6, "admin006", "赵伟", "park", "安保部", "133****7623", "2026-03-26 09:18", "enabled"),
        new AdminItem(7, "admin007", "周敏", "property", "物业管理处", "132****4587", "2026-03-24 14:22", "enabled"),
        new AdminItem(8, "admin008", "吴涛", "super", "园区运营中心", "131****8791", "2026-03-27 11:30", "enabled"),
        new AdminItem(9, "admin009", "孙丽", "park", "财务部", "130****3456", "2026-03-26 15:40", "enabled"),
        new AdminItem(10, "admin010", "杨帆", "property", "安保部", "129****7890", "2026-03-23 11:15", "disabled")
    );

    private final List<FeedbackItem> feedbacks = List.of(
        new FeedbackItem("FB20260301001", "张先生", "facility", "建议在园区内增加更多休息座椅，方便员工午休时使用。", "2026-03-25 14:32", "pending", 0),
        new FeedbackItem("FB20260301002", "李女士", "service", "前台服务人员态度有待改善，建议加强培训。", "2026-03-25 10:15", "processing", 12),
        new FeedbackItem("FB20260301003", "王经理", "feature", "希望上线线上报修系统，方便快捷地提交设施维护请求。", "2026-03-24 16:48", "replied", 24),
        new FeedbackItem("FB20260301004", "刘先生", "other", "园区周边交通高峰期拥堵严重，建议协调增加公交班次。", "2026-03-24 09:20", "closed", 48),
        new FeedbackItem("FB20260301005", "陈女士", "facility", "地下停车场灯光较暗，建议增加照明设施。", "2026-03-23 15:06", "replied", 36),
        new FeedbackItem("FB20260301006", "赵总监", "service", "物业响应速度较快，问题能及时得到处理，服务满意。", "2026-03-23 11:42", "pending", 0),
        new FeedbackItem("FB20260301007", "周经理", "feature", "建议开发园区APP，提供通知公告、设施预约等功能。", "2026-03-22 14:25", "processing", 72),
        new FeedbackItem("FB20260301008", "吴先生", "other", "园区绿化做得很好，环境优美，希望能继续保持。", "2026-03-22 08:55", "closed", 12),
        new FeedbackItem("FB20260301009", "孙女士", "facility", "建议在园区入口处设置指示牌，方便访客导航。", "2026-03-21 16:30", "replied", 20),
        new FeedbackItem("FB20260301010", "郑先生", "service", "餐厅饭菜质量下降，建议加强食品安全管理。", "2026-03-21 09:15", "processing", 36)
    );

    public List<EnterpriseItem> enterprises() {
        return enterprises;
    }

    public List<SpaceItem> spaces() {
        return spaces;
    }

    public List<ApplyItem> applies() {
        return applies;
    }

    public List<ContractItem> contracts() {
        return contracts;
    }

    public List<ParkingSpaceItem> parkingSpaces() {
        return parkingSpaces;
    }

    public List<RepairItem> repairs() {
        return repairs;
    }

    public List<NoticeItem> notices() {
        return notices;
    }

    public List<AdminItem> admins() {
        return admins;
    }

    public List<FeedbackItem> feedbacks() {
        return feedbacks;
    }
}
