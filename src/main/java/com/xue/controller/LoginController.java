package com.xue.controller;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.xue.config.Constants;
import com.xue.entity.model.*;
import com.xue.repository.dao.UserMapper;
import com.xue.service.LoginService;
import com.xue.service.WebPushService;
import com.xue.service.WechatPayService;
import com.xue.util.HttpUtil;
import jxl.Cell;
import jxl.Sheet;
import jxl.Workbook;
import jxl.read.biff.BiffException;
import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.io.FileUtils;
import org.apache.tomcat.util.bcel.Const;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import redis.clients.jedis.Jedis;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.*;
import java.nio.file.Files;
import java.text.DecimalFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.LocalTime;
import java.util.*;

@Controller
public class LoginController {
	
	private Logger logger = LoggerFactory.getLogger(this.getClass());
	private static final String tample10 ="{\"page\": \"pages/index/index\",\"touser\":\"openid\",\"template_id\":\"LlmWw436tKz1DwZzpWmgnIBFAtXCUj_HxDN7xub03e4\",\"data\":{\"thing1\":{\"value\": \"AA\"},\"time5\":{\"value\": \"time\"},\"thing3\":{\"value\": \"A1\"}}}";

	@Autowired
	private LoginService loginService;

	@Autowired
	private WechatPayService wechatPayService;

	@Autowired
	private WebPushService webPushService;

	@Autowired
	private UserMapper dao;

	@RequestMapping("/produceClassRemindRedis")
	@ResponseBody
	public void  produceClassRemindRedis(){
		loginService.produceClassRemindRedis("none","all");
	}

	@RequestMapping("/testRedis")
	@ResponseBody
	public void  testRedis(){
		Jedis jedis = new Jedis("127.0.0.1", 6379);
		jedis.zadd("delay_queue",1788335753,"taskData");
		System.out.println("11");
	}

	@RequestMapping("/sendLeaveRemind")
	@ResponseBody
	public String sendLeaveRemind(String token, String openid, String studio,String subject,String student_name,String date_time,String mark_leave,String makeup_date){
		String result = null;
		String url = "https://api.weixin.qq.com/cgi-bin/message/subscribe/send?access_token=" + token;
		JSONObject queryJson = JSONObject.parseObject(tample10);

		queryJson.put("touser",openid);
		queryJson.getJSONObject("data").getJSONObject("thing1").put("value",subject + "_" + student_name);
		queryJson.getJSONObject("data").getJSONObject("time5").put("value",date_time);
		queryJson.getJSONObject("data").getJSONObject("thing3").put("value",mark_leave+"_补" + makeup_date);

		queryJson.put("page","/pages/leaverecord/leaverecord?share_studio=" + studio + "&share_student_name=" + student_name + "&share_subject=" + subject + "&share_openid=" + openid);


		String param="access_token="+ token +"&data=" + queryJson.toJSONString();
		System.out.printf("param:"+param);
		try {
			result = HttpUtil.sendPostJson(url	,queryJson.toJSONString());
			System.out.printf("res:" + result);

		} catch (Exception e) {
			e.printStackTrace();
		}
		return result;
	}

	@RequestMapping("/getOpenidOfficial")
	@ResponseBody
	public void getOpenidOfficial(){
		loginService.getOpenidOfficial();
	}

	@RequestMapping("/updateOpenidOfficialByOpenid")
	@ResponseBody
	public void updateOpenidOfficialByOpenid(String openid,String unionid){
		loginService.updateOpenidOfficialByOpenid(openid,unionid);
	}

	@RequestMapping("/sendConsumeLesson")
	@ResponseBody
	public String sendConsumeLesson(String openid,String consume_lesson_amount,String student_name,String subject,String date_time){
		String result = null;
		String url_send = null;
		String model ="{\"touser\":\"openid\",\"template_id\":\"cxL6AZ7ROg7aAlcDDi5M4KZLkzNy1bQRT8wxBbfzAww\",\"appid\":\"wxa3dc1d41d6fa8284\",\"data\":{\"time5\":{\"value\": \"AA\"},\"thing2\":{\"value\": \"AA\"},\"short_thing3\":{\"value\": \"A1\"},\"short_thing4\":{\"value\": \"A1\"}},\"miniprogram\":{\"appid\":\"wxa3dc1d41d6fa8284\",\"pagepath\":\"/pages/index/index\"}}";

		List<User> users = dao.getUser(openid);
		User user = users.get(0);
		String campus = user.getCampus();
		String studio = user.getStudio();
		String official_openid = user.getOfficial_openid();

		List<Lesson> lessons = dao.getLessonByNameSubject(student_name, studio,subject,campus);
		int left_amount = 0;
		if(lessons.size()>0){
			Float left_amount_get = lessons.get(0).getLeft_amount();
			left_amount = Math.round(left_amount_get);
		}

		try {
			String token = loginService.getToken("MOMO_OFFICIAL");
			url_send = "https://api.weixin.qq.com/cgi-bin/message/template/send?access_token=" + token;
			if(official_openid != null){
			String[] official_list = official_openid.split(",");
			for(int j=0;j<official_list.length;j++){
				String official_openid_get = official_list[j];
				JSONObject queryJson = JSONObject.parseObject(model);
				queryJson.put("touser",official_openid_get);
				queryJson.getJSONObject("data").getJSONObject("time5").put("value",date_time);
				queryJson.getJSONObject("data").getJSONObject("thing2").put("value",subject+"_"+student_name);
				queryJson.getJSONObject("data").getJSONObject("short_thing3").put("value",consume_lesson_amount+"课时");
				queryJson.getJSONObject("data").getJSONObject("short_thing4").put("value",left_amount+"课时");
				queryJson.getJSONObject("miniprogram").put("pagepath","/pages/signuprecord/signuprecord?student_name=" + student_name + "&studio=" + studio + "&subject=" + subject + "&openid=" + openid);

				System.out.println("MOMO_OFFICIAL_PARAM:" + queryJson.toJSONString());
				result = HttpUtil.sendPostJson(url_send,queryJson.toJSONString());
				System.out.printf("MOMO_OFFICIAL_RES:" + result);
			}
		}

		} catch (Exception e) {
			e.printStackTrace();
		}

		return result;
	}

	//	获取token
	@RequestMapping("/sendPostRemind")
	@ResponseBody
	public String sendPostRemind(String openid,String class_name,String student_name,String class_number,String duration,String date_time){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳
		String result = null;
		String url_send = null;
		String model ="{\"touser\":\"openid\",\"template_id\":\"kYl_eizTO2EZWIgfSw1ZAUMoS7NF4hTNAhaFBGY-_JA\",\"appid\":\"wxa3dc1d41d6fa8284\",\"data\":{\"first\":{\"value\": \"AA\"},\"keyword1\":{\"value\": \"A1\"},\"keyword2\":{\"value\": \"A1\"},\"keyword3\":{\"value\": \"A1\"},\"keyword4\":{\"value\": \"A1\"},\"remark\":{\"value\": \"A1\"}},\"miniprogram\":{\"appid\":\"wxa3dc1d41d6fa8284\",\"pagepath\":\"/pages/index/index\"}}";

		List<User> users = dao.getUser(openid);
		User user = users.get(0);
		String studio = user.getStudio();
		String comment_style = user.getComment_style();
		String role = user.getRole();
		String official_openid = user.getOfficial_openid();

		try {
			String token = loginService.getToken("MOMO_OFFICIAL");
			url_send = "https://api.weixin.qq.com/cgi-bin/message/template/send?access_token=" + token;
			if(official_openid != null){
				String[] official_list = official_openid.split(",");
				for(int j=0;j<official_list.length;j++){
					String official_openid_get = official_list[j];
					JSONObject queryJson = JSONObject.parseObject(model);
					queryJson.put("touser",official_openid_get);
					queryJson.getJSONObject("data").getJSONObject("keyword1").put("value",class_number);
					queryJson.getJSONObject("data").getJSONObject("keyword2").put("value",class_name + "_" + student_name);
					queryJson.getJSONObject("data").getJSONObject("keyword3").put("value",duration);
					queryJson.getJSONObject("data").getJSONObject("keyword4").put("value",create_time);
					String class_target_bak = class_number.split("_")[1];
					if(class_target_bak.equals("课后点评")){
						class_target_bak = "课评";
					}

					queryJson.getJSONObject("miniprogram").put("pagepath","/pages/detail/detail?openid=" + openid + "&studio=" + studio + "&comment_style=" + comment_style + "&role=" + role + "&class_target_bak=" + class_target_bak + "&duration=" + duration + "&date_time=" + date_time + "&student_name=" + student_name);

					System.out.println("MOMO_OFFICIAL_PARAM:" + queryJson.toJSONString());
					result = HttpUtil.sendPostJson(url_send,queryJson.toJSONString());
					System.out.printf("MOMO_OFFICIAL_RES:" + result);
				}
			}

		} catch (Exception e) {
			e.printStackTrace();
		}
		return result;
	}

	//	获取token
	@RequestMapping("/sendSignUpRemind")
	@ResponseBody
	public String sendSignUpRemind(String openid,String student_name,String date_time,String class_count,String subject,String class_number,String card_id){
		String result = null;
		String url_send = null;
		String model ="{\"touser\":\"openid\",\"template_id\":\"Z0mHLtqz1JNHvxTFt2QoiZ2222-FN1TVWEttoWKV12c\",\"appid\":\"wxa3dc1d41d6fa8284\",\"data\":{\"first\":{\"value\": \"AA\"},\"keyword1\":{\"value\": \"A1\"},\"keyword2\":{\"value\": \"A1\"},\"keyword3\":{\"value\": \"A1\"},\"keyword4\":{\"value\": \"A1\"},\"remark\":{\"value\": \"A1\"}},\"miniprogram\":{\"appid\":\"wxa3dc1d41d6fa8284\",\"pagepath\":\"/pages/index/index\"}}";
		String model_card ="{\"touser\":\"openid\",\"template_id\":\"3kqSFRikIkl4J9B4mBCcbLiLlrNtvHBOgv2hZRRIT-M\",\"appid\":\"wxa3dc1d41d6fa8284\",\"data\":{\"time4\":{\"value\": \"AA\"},\"thing18\":{\"value\": \"A1\"},\"time5\":{\"value\": \"A1\"}},\"miniprogram\":{\"appid\":\"wxa3dc1d41d6fa8284\",\"pagepath\":\"/pages/index/index\"}}";

		List<User> users = dao.getUser(openid);
		User user = users.get(0);
		String campus = user.getCampus();
		String official_openid = user.getOfficial_openid();
		String studio = user.getStudio();

		List<Lesson> lessons = dao.getLessonByNameSubject(student_name, studio,subject,campus);
		Float count = 0.0f;
		Float left = 0.0f;
		if(lessons.size()>0){
			count = lessons.get(0).getMinus();
			left = lessons.get(0).getLeft_amount();
		}

		if(Float.parseFloat(class_count) != 100){
			count = Float.parseFloat(class_count);
		}

		String end_date = null;
		if("卡签".equals(class_number)){
			List<Card> cards = dao.getCardById(card_id);
			end_date = cards.get(0).getEnd_date();
		}

		String thing8 = "本次扣课" + count + "课时";

		try {
			String token = loginService.getToken("MOMO_OFFICIAL");
			url_send = "https://api.weixin.qq.com/cgi-bin/message/template/send?access_token=" + token;
			if(official_openid != null){
				String[] official_list = official_openid.split(",");
				for(int j=0;j<official_list.length;j++){
					String official_openid_get = official_list[j];
					JSONObject queryJson = null;
					if("卡签".equals(class_number)){
						queryJson = JSONObject.parseObject(model_card);
						queryJson.put("touser",official_openid_get);
						queryJson.getJSONObject("data").getJSONObject("time4").put("value",date_time);
						queryJson.getJSONObject("data").getJSONObject("thing18").put("value",class_number + "("+subject+student_name+")");
						queryJson.getJSONObject("data").getJSONObject("time5").put("value",end_date);
						queryJson.getJSONObject("miniprogram").put("pagepath","/pages/cardrecord/cardrecord?student_name=" + student_name + "&studio=" + studio + "&subject=" + subject + "&openid=" + openid + "&card_id=" + card_id);
					}else {
						queryJson = JSONObject.parseObject(model);
						queryJson.put("touser",official_openid_get);
						queryJson.getJSONObject("data").getJSONObject("keyword1").put("value",date_time);
						queryJson.getJSONObject("data").getJSONObject("keyword2").put("value",class_number + "("+subject+student_name+")");
						queryJson.getJSONObject("data").getJSONObject("keyword3").put("value",thing8);
						queryJson.getJSONObject("data").getJSONObject("keyword4").put("value",left + "课时");
						queryJson.getJSONObject("miniprogram").put("pagepath","/pages/signuprecord/signuprecord?student_name=" + student_name + "&studio=" + studio + "&subject=" + subject + "&openid=" + openid + "&campus=" + campus);

					}

					System.out.println("OFFICIAL_PARAM:" + queryJson.toJSONString());
					result = HttpUtil.sendPostJson(url_send,queryJson.toJSONString());
					System.out.printf("OFFICIAL_RES:" + result);
				}
			}

		} catch (Exception e) {
			e.printStackTrace();
		}

		return result;
	}

	//	获取token
	@RequestMapping("/sendNotice")
	@ResponseBody
	public String sendNotice(String openid,String title,String content){
		String result = null;
		String url_send = null;
		String model ="{\"touser\":\"openid\",\"template_id\":\"O9vQEneXUbkhdCuWW_-hQEGqUztTXQ8g0Mrgy97VAuI\",\"appid\":\"wxa3dc1d41d6fa8284\",\"data\":{\"first\":{\"value\": \"AA\"},\"keyword1\":{\"value\": \"A1\"},\"keyword2\":{\"value\": \"A1\"},\"remark\":{\"value\": \"A1\"}},\"miniprogram\":{\"appid\":\"wxa3dc1d41d6fa8284\",\"pagepath\":\"/pages/index/index\"}}";

		List<User> users = dao.getUser(openid);
		User user = users.get(0);
		String studio = user.getStudio();
		String official_openid = user.getOfficial_openid();

		String content_head = null;
		if(content.length() > 10){
			content_head = content.substring(0, 10) + "...";
		}

		try {
			String token = loginService.getToken("MOMO_OFFICIAL");
			url_send = "https://api.weixin.qq.com/cgi-bin/message/template/send?access_token=" + token;
			if(official_openid != null){
				String[] official_list = official_openid.split(",");
				for(int j=0;j<official_list.length;j++){
					String official_openid_get = official_list[j];
					JSONObject queryJson = JSONObject.parseObject(model);
					queryJson.put("touser",official_openid_get);
					queryJson.getJSONObject("data").getJSONObject("keyword1").put("value",title);
					queryJson.getJSONObject("data").getJSONObject("keyword2").put("value",content_head);
					queryJson.getJSONObject("miniprogram").put("pagepath","/pages/noticedetail/noticedetail?openid=" + openid);

					System.out.println("MOMO_OFFICIAL_PARAM:" + queryJson.toJSONString());
					result = HttpUtil.sendPostJson(url_send,queryJson.toJSONString());
					System.out.printf("MOMO_OFFICIAL_RES:" + result);
				}
			}
		} catch (Exception e) {
			e.printStackTrace();
		}

		return result;
	}

	@RequestMapping("/getQrCode")
	@ResponseBody
	public JSONObject getQrCode(String type,String id){
		JSONObject jsonObject = new JSONObject();
		String token = loginService.getToken("MOMO");
		String scene = "type="+ type + "&id=" + id;

		// 登陆码 type = 1，id = boss 的 user 表 id
		// 邀请码 type = 2，id = boss 的 user 表 id
		// 预约码 type = 5，id = boss 的 user 表 id
		String studio = null;
		if("1".equals(type) || "2".equals(type) || "5".equals(type)){
			List<User> users = dao.getUserById(id);
			User user = users.get(0);
			studio = user.getStudio();
		}

		// 绑定码，type = 3，id = lesson 表 id
		if("3".equals(type)){
			List<Lesson> lessons =dao.getLessonById(id);
			Lesson lesson = lessons.get(0);
			studio = lesson.getStudio();
		}

        // 活动码，type = 4，id = goods_list 的 id;
        if("4".equals(type)){
            List<GoodsList> goodsLists =dao.getGoodsListById(id);
            GoodsList goodsList = goodsLists.get(0);
            studio = goodsList.getStudio();
        }

		try {
			String url = "https://api.weixin.qq.com/wxa/getwxacodeunlimit?access_token=" + token;
			Map<String,String> param = new HashMap<> () ;
			param.put("scene",scene);
			String page = "pages/welcome/welcome";
			if("4".equals(type)){
				page = "pages/groupbuy/groupbuy";
			}
			if("5".equals(type)){
				page = "pages/reservation/reservation";
			}
			param.put("page",page);
			String json = JSON.toJSONString(param) ;
			ByteArrayInputStream inputStream = HttpUtil.sendBytePost(url, json);
			byte[] bytes = new byte[inputStream.available()];
			inputStream.read(bytes);
			String imageString = Base64.getEncoder().encodeToString(bytes);

			// 上传二维码
			String studio_md5 = DigestUtils.md5Hex(studio + type+ id);
			String serverPath = "/data/uploadRr";
			String fileName = studio_md5 + ".png";
			File file = new File(serverPath, fileName);
			try (FileOutputStream fos = new FileOutputStream(file)) {
				fos.write(bytes);
			}

			jsonObject.put("imageString", imageString);
			jsonObject.put("fileName", fileName);
		} catch (Exception e) {
			e.printStackTrace();
		}

		return jsonObject;
	}

	@RequestMapping("/sendComment")
	@ResponseBody
	public String sendComment(String openid,String student_name,String class_name,String id,String class_target){
		SimpleDateFormat df = new SimpleDateFormat("yyyy年MM月dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());
		String result = null;
		String url_send = null;
		String model ="{\"touser\":\"openid\",\"template_id\":\"r4UhyPAsqJwh8uUghKcxzSqM5_XNIxZzjn2zFZlhST0\",\"appid\":\"wxa3dc1d41d6fa8284\",\"data\":{\"thing5\":{\"value\": \"AA\"},\"thing1\":{\"value\": \"A1\"},\"time2\":{\"value\": \"A1\"}},\"miniprogram\":{\"appid\":\"wxa3dc1d41d6fa8284\",\"pagepath\":\"/pages/index/index\"}}";
		String token = loginService.getToken("MOMO_OFFICIAL");

		List<User> users = dao.getUser(openid);
		User user = users.get(0);
		String studio = user.getStudio();
		String campus = user.getCampus();
		String nick_name = user.getNick_name();
		if(class_name.length() > 10){
			class_name = class_name.substring(0, 10);
		}

		try {
			List<User> list = dao.getUserByStudent(student_name,studio,campus);
			List<User> list1 = dao.getBossByStudio(studio);
			list.addAll(list1);
			for (int i = 0; i < list.size(); i++) {
				User user_get = list.get(i);
				String official_openid = user_get.getOfficial_openid();
				String openid_get = user_get.getOpenid();
				url_send = "https://api.weixin.qq.com/cgi-bin/message/template/send?access_token=" + token;
				if(official_openid != null && openid != openid_get){
					String[] official_list = official_openid.split(",");
					for(int j=0;j<official_list.length;j++){
						String official_openid_get = official_list[j];
						JSONObject queryJson = JSONObject.parseObject(model);
						queryJson.put("touser",official_openid_get);
						queryJson.getJSONObject("data").getJSONObject("thing5").put("value",student_name + "_" + class_name);
						queryJson.getJSONObject("data").getJSONObject("thing1").put("value",nick_name);
						queryJson.getJSONObject("data").getJSONObject("time2").put("value",create_time);
						queryJson.getJSONObject("miniprogram").put("pagepath","/pages/detail/detail?id=" + id + "&class_target=" + class_target + "&openid=" + openid_get);

						System.out.println("MOMO_OFFICIAL_PARAM:" + queryJson.toJSONString());
						result = HttpUtil.sendPostJson(url_send,queryJson.toJSONString());
						System.out.printf("MOMO_OFFICIAL_RES:" + result);
					}
				}
			}
		} catch (Exception e) {
			e.printStackTrace();
		}

		return result;
	}

	//	获取token
	@RequestMapping("/sendOrderPaymentNotice")
	@ResponseBody
	public String sendOrderPaymentNotice(String openid,String amount,Integer days,String mark){
		Calendar cal = Calendar.getInstance();
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		String result = null;

		// 蓝桃续费
		if("蓝桃续费".equals(mark)){
			List<RestaurantUser> restaurantUsers = dao.getRestaurantUser(openid);
			RestaurantUser restaurantUser = restaurantUsers.get(0);
			String restaurant = restaurantUser.getRestaurant();
			String expired_time = restaurantUser.getExpired_time();

			if(("请录入商铺").equals(restaurant)){
				return "no_studio";
			}

			long diff = 0;
			try {
				Date date1 = df.parse(create_time);
				Date date2 = df.parse(expired_time);
				diff = date2.getTime() - date1.getTime();
			} catch (ParseException e) {
				throw new RuntimeException(e);
			}

			// 根据时间判断续期起点
			try {
				if(diff > 0){
					cal.setTime(df.parse(expired_time));
				}else {
					cal.setTime(df.parse(create_time));
				}
			} catch (ParseException e) {
				throw new RuntimeException(e);
			}
			cal.add(cal.DATE,days);
			String expired_time_new = df.format(cal.getTime());

			// 更新有效期
			restaurantUser.setExpired_time(expired_time_new);
			restaurantUser.setMember("付费会员");
			restaurantUser.setRole("boss");
			restaurantUser.setDays(Math.toIntExact(days));
			restaurantUser.setIs_free(0);

			// 老用户续费
			dao.updateRestaurantUserByBoss(restaurantUser);

			// 商户入驻
			List<Merchant> merchants = dao.getMerchant(restaurant,restaurant,Constants.order_appid);
			if(merchants.size() == 0){
				Merchant merchant = new Merchant();
				merchant.setType("商户平台");
				merchant.setAppid(Constants.order_appid);
				merchant.setSub_appid(Constants.order_appid);
				merchant.setOpenid(openid);
				merchant.setMchid(Constants.MCH_ID);
				merchant.setSub_mchid(Constants.MCH_ID);
				merchant.setCreate_time(create_time);
				merchant.setStudio(restaurant);
				merchant.setCampus(restaurant);
				dao.insertMerchant(merchant);
			}

			// 入账
			String book_mark = "半年卡";
			if(days == 7){
				book_mark = "7天卡";
			}
			if(days == 365){
				book_mark = "全年卡";
			}

			Book book =new Book();
			book.setStudio("大雄工作室");
			book.setCampus("大雄工作室");
			book.setType("收入");
			book.setMark(restaurant + "_" + book_mark + "_" + days);
			book.setAmount(Float.parseFloat(amount));
			book.setCreate_time(create_time);
			dao.insertBook(book);

			// 通知管理员
			loginService.sendFeedback(Constants.order_admin_openid,restaurant,expired_time_new,days.toString(),mark);
			// 通知客户
			loginService.sendFeedback(openid,restaurant,expired_time_new,days.toString(),mark);
		}

		// 桃子空间
		if("桃空续费".equals(mark)){

			List<BookUser> bookUsers = dao.getBookUser(openid);
			BookUser bookUser = bookUsers.get(0);
			String expired_time = bookUser.getExpired_time();

			long diff = 0;
			try {
				Date date1 = df.parse(create_time);
				Date date2 = df.parse(expired_time);
				diff = date2.getTime() - date1.getTime();
			} catch (ParseException e) {
				throw new RuntimeException(e);
			}

			// 根据时间判断续期起点
			try {
				if(diff > 0){
					cal.setTime(df.parse(expired_time));
				}else {
					cal.setTime(df.parse(create_time));
				}
			} catch (ParseException e) {
				throw new RuntimeException(e);
			}
			cal.add(cal.DATE,days);
			String expired_time_new = df.format(cal.getTime());

			bookUser.setExpired_time(expired_time_new);
			bookUser.setRole("boss");

			dao.updateBookUserDetail(bookUser);
		}

		return result;
	}

	@RequestMapping("/sendPaymentNotice")
	@ResponseBody
	public String sendPaymentNotice(String openid,String amount,Integer days,String mark){
		Calendar cal = Calendar.getInstance();
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		String result = null;
		String model ="{\"touser\":\"openid\",\"template_id\":\"icj6FVVB2sdpUGbwLvZ3kYnLYMPTYTlXbwxCsXkQ7Hk\",\"appid\":\"wxa3dc1d41d6fa8284\",\"data\":{\"thing2\":{\"value\": \"AA\"},\"thing4\":{\"value\": \"A1\"},\"character_string3\":{\"value\": \"A1\"},\"time6\":{\"value\": \"A1\"}},\"miniprogram\":{\"appid\":\"wxa3dc1d41d6fa8284\",\"pagepath\":\"/pages/index/index\"}}";

		List<User> users = dao.getUser(openid);
		User user = users.get(0);
		String studio = user.getStudio();
		String nick_name = user.getNick_name();
		String expired_time = user.getExpired_time();
		String member = user.getMember();
		String role = user.getRole();

		if(("请录入工作室").equals(studio)){
			return "no_studio";
		}

		long diff = 0;
		try {
			Date date1 = df.parse(create_time);
			Date date2 = df.parse(expired_time);
			diff = date2.getTime() - date1.getTime();
		} catch (ParseException e) {
			throw new RuntimeException(e);
		}

		// 系统续费
		if("系统续费".equals(mark)){
			// 根据时间判断续期起点
			try {
				if(diff > 0){
					cal.setTime(df.parse(expired_time));
				}else {
					cal.setTime(df.parse(create_time));
				}
			} catch (ParseException e) {
				throw new RuntimeException(e);
			}
			cal.add(cal.DATE,days);
			String expired_time_new = df.format(cal.getTime());

			// 更新有效期
			User user_new=new User();
			user_new.setExpired_time(expired_time_new);
			user_new.setStudio(studio);
			user_new.setCreate_time(create_time);
			user_new.setUser_type("老用户");
			user_new.setRole("boss");
			user_new.setDays(Math.toIntExact(days));
			user_new.setOpenid(openid);

			// 老用户续费
			if(	!"自由会员".equals(member)){
				dao.updateUserPayBoss(user_new);
			}

			// 未过期用户续费
			if(!"client".equals(role)){
				dao.updateUserPay(user_new);
				if("自由会员".equals(member)){
					dao.updateUserMemberByOpenid(openid,"黄金会员");
				}
			}


			// 新用户续费
			if("client".equals(role) && "自由会员".equals(member)){
				dao.updateUsertype(user_new);
				dao.updateUserMemberByOpenid(openid,"黄金会员");
			}

			// 入账
			String book_mark = "月卡";
			if(Float.parseFloat(amount) == 7){
				book_mark = "7天卡";
			}
			if(Float.parseFloat(amount) > 300){
				book_mark = "年卡";
			}

			Book book =new Book();
			book.setStudio("大雄工作室");
			book.setCampus("大雄工作室");
			book.setType("收入");
			book.setMark(studio + "_" + book_mark + "_" + days);
			book.setAmount(Float.parseFloat(amount));
			book.setCreate_time(create_time);
			dao.insertBook(book);

			// 通知管理员
			loginService.sendFeedback(Constants.admin_openid,studio,expired_time_new,days.toString(),mark);
			// 通知客户
			loginService.sendFeedback(openid,studio,expired_time_new,days.toString(),mark);
		}else{
			// 发提现通知给管理员
			String token = loginService.getToken("MOMO_OFFICIAL");
			String url_send = "https://api.weixin.qq.com/cgi-bin/message/template/send?access_token=" + token;
			JSONObject queryJson = JSONObject.parseObject(model);
			queryJson.put("touser", Constants.official_admin_openid);
			queryJson.getJSONObject("data").getJSONObject("thing16").put("value",studio+"_"+nick_name);
			queryJson.getJSONObject("data").getJSONObject("thing17").put("value","金额" + amount +"元,续期" + days + "天" );
			queryJson.getJSONObject("data").getJSONObject("short_thing5").put("value",mark);

			System.out.println("MOMO_OFFICIAL_PARAM:" + queryJson.toJSONString());
			result = HttpUtil.sendPostJson(url_send,queryJson.toJSONString());
			System.out.printf("MOMO_OFFICIAL_RES:" + result);
		}

		return result;
	}

	@RequestMapping("/sendFeedback")
	@ResponseBody
	public void sendFeedback(String openid,String target_studio,String expired_time,String days,String mark){
		loginService.sendFeedback(openid,target_studio,expired_time,days,mark);
	}

	//客户下单通知
	@RequestMapping("/sendOrderNotice")
	@ResponseBody
	public void sendOrderNotice(String openid,String goods_name){
		loginService.sendOrderNotice(openid,goods_name);
	}

	//客户下单通知
	@RequestMapping("/sendDeliverNotice")
	@ResponseBody
	public String sendDeliverNotice(String openid,String goods_name){
		SimpleDateFormat df = new SimpleDateFormat("yyyy年MM月dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());
		String result = null;
		String url_send = null;
		String model ="{\"touser\":\"openid\",\"template_id\":\"95nY7GRp4krnen1t5pL67MoQdveejBN0nDPpEaUOTxU\",\"appid\":\"wxa3dc1d41d6fa8284\",\"data\":{\"thing17\":{\"value\": \"AA\"},\"thing2\":{\"value\": \"A1\"},,\"thing29\":{\"value\": \"A1\"},\"time4\":{\"value\": \"A1\"}},\"miniprogram\":{\"appid\":\"wxa3dc1d41d6fa8284\",\"pagepath\":\"/pages/index/index\"}}";
		String token = loginService.getToken("MOMO_OFFICIAL");


		try {
			List<User> list = dao.getUser(openid);
			User user_get = list.get(0);
			String official_openid = user_get.getOfficial_openid();
			String studio = user_get.getStudio();
			String nick_name = user_get.getNick_name();
			String location = user_get.getLocation();
			String role = user_get.getRole();
			url_send = "https://api.weixin.qq.com/cgi-bin/message/template/send?access_token=" + token;
			if(official_openid != null){
				String[] official_list = official_openid.split(",");
				for(int j=0;j<official_list.length;j++){
					String official_openid_get = official_list[j];
					JSONObject queryJson = JSONObject.parseObject(model);
					queryJson.put("touser",official_openid_get);
					queryJson.getJSONObject("data").getJSONObject("thing17").put("value",goods_name);
					queryJson.getJSONObject("data").getJSONObject("thing2").put("value",nick_name);
					queryJson.getJSONObject("data").getJSONObject("thing29").put("value",location);
					queryJson.getJSONObject("data").getJSONObject("time4").put("value",create_time);
					queryJson.getJSONObject("miniprogram").put("pagepath","/pages/my_order/my_order?studio=" + studio + "&openid=" + openid + "&role=" + role);

					System.out.println("MOMO_OFFICIAL_PARAM:" + queryJson.toJSONString());
					result = HttpUtil.sendPostJson(url_send,queryJson.toJSONString());
					System.out.printf("MOMO_OFFICIAL_RES:" + result);
				}
			}
		} catch (Exception e) {
			e.printStackTrace();
		}

		return result;
	}


	//	获取token
	@RequestMapping("/sendClassRemind")
	@ResponseBody
	public String sendClassRemind(String openid, String duration_in, String studentname,String remindDay,String class_number,String id){
		String result = null;
		String url_send = null;
		String token = null;
		String tample6 ="{\"touser\":\"openid\",\"template_id\":\"MFu-qjMY5twe6Q00f6NaR-cBEn3QYajFquvtysdxk8o\",\"appid\":\"wxa3dc1d41d6fa8284\",\"data\":{\"thing1\":{\"value\": \"time\"},\"time3\":{\"value\": \"A1\"},\"thing2\":{\"value\": \"A1\"}},\"miniprogram\":{\"appid\":\"wxa3dc1d41d6fa8284\",\"pagepath\":\"/pages/index/index\"}}";
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd");
		Date date =new Date();
		String now_date = df.format(date);

		try {
			//判断是否已发
			if(id == null || id.isEmpty() || "undefined".equals(id)){
				return "id is null";
			}
			List<Schedule> schedules = dao.getScheduleById(Integer.parseInt(id));
			Schedule schedule = schedules.get(0);
			String send_status = schedule.getSend_status();
			String duration = schedule.getDuration();
			String hour_get = duration.split(":")[0];
			int hour = Integer.parseInt(hour_get);
			int hour_now = LocalTime.now().getHour();

			token = loginService.getToken("MOMO_OFFICIAL");
			url_send = "https://api.weixin.qq.com/cgi-bin/message/template/send?access_token=" + token;
			List<User> users  = dao.getUser(openid);
			if(users.size()>0 && !now_date.equals(send_status) && hour >= hour_now){
				User user = users.get(0);
				String official_openid = user.getOfficial_openid();
				String studio = user.getStudio();
				if(official_openid != null){
					String[] official_list = official_openid.split(",");
					for(int j=0;j<official_list.length;j++){
						String official_openid_get = official_list[j];
						JSONObject queryJson2 = JSONObject.parseObject(tample6);
						queryJson2.put("touser",official_openid_get);
						queryJson2.getJSONObject("data").getJSONObject("thing1").put("value",studentname);
						queryJson2.getJSONObject("data").getJSONObject("time3").put("value",remindDay + " " + duration.split("-")[0]);
						queryJson2.getJSONObject("data").getJSONObject("thing2").put("value", class_number);

						System.out.println("json2:" + queryJson2.toJSONString());
						result = HttpUtil.sendPostJson(url_send,queryJson2.toJSONString());
						System.out.printf("res22:" + result);

						dao.updateClassSendStatus(id,now_date);
					}
				}
			}

		} catch (Exception e) {
			e.printStackTrace();
		}
		return result;
	}

	//	获取Openid
	@RequestMapping("/getOpenid")
	@ResponseBody
	public String getOpenid(String code,String app){
		String openid = loginService.getOpenid(code,app);
		return openid;
	}

	//	获取Openid
	@RequestMapping("/getToken")
	@ResponseBody
	public String getToken(String app){
		String token = loginService.getToken(app);
		return token;
	}

	//	获取全部
	@RequestMapping("/getMessage")
	@ResponseBody
	public List getMessage(String studio,Integer page,String comment_style,String openid,String role,String class_target_bak){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			list = loginService.getMessage(studio,page,comment_style,openid,role,class_target_bak,campus);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getCommentModel")
	@ResponseBody
	public List getCommentModel(String openid,String date_time,String duration,String class_number){
		List list = null;
		try {
			list = loginService.getCommentModel(openid,date_time,duration,class_number);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getContract")
	@ResponseBody
	public List getContract(String openid){
		List list = null;
		try {
			list = loginService.getContract(openid);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getPost")
	@ResponseBody
	public List getPost(String studio,Integer page,String openid,String type){
		List list = null;
		try {
			list = loginService.getPost(studio,page,openid,type);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取全部
	@RequestMapping("/getGrowthRecord")
	@ResponseBody
	public List getGrowthRecord(String openid,Integer page,String student_name){
		List list = null;
		try {
			list = loginService.getGrowthRecord(openid,page,student_name);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getMessageGrowthByMonth")
	@ResponseBody
	public List getMessageGrowthByMonth(String openid,Integer page,String student_name,String month_time){
		List list = null;
		try {
			list = loginService.getMessageGrowthByMonth(openid,page,student_name,month_time);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取学生的课程数
	@RequestMapping("/getLessonByName")
	@ResponseBody
	public List getLessonByName(String student_name,String studio,String openid){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			list = loginService.getLessonByName(student_name,studio,campus);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/buyLesson")
	@ResponseBody
	public String buyLesson(String gift_id, String student_name, String subject, String openid){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
		String create_time = df.format(new Date());
		List list = null;
		try {
			List<User> users =dao.getUser(openid);
			User user = users.get(0);
			String studio = user.getStudio();
			String campus = user.getCampus();

			List<GiftList> giftLists = dao.getGiftListById(gift_id);
			GiftList giftList = giftLists.get(0);
			Integer coins = giftList.getCoins();
			Float price = giftList.getPrice();

			List<Lesson> lessons = dao.getLessonLikeName(studio,student_name,campus);
			Lesson lesson = lessons.get(0);
			loginService.updateLesson(lesson,(float)coins,0.0f,"全科目",campus);

			LessonPackage lessonPackage = new LessonPackage();
			lessonPackage.setCampus(campus);
			lessonPackage.setStudio(studio);
			lessonPackage.setStudent_name(student_name);
			lessonPackage.setSubject(subject);
			lessonPackage.setGive_lesson(0.0f);
			lessonPackage.setAll_lesson((float)coins);
			lessonPackage.setTotal_money(price);
			lessonPackage.setDiscount_money(0.0f);
			lessonPackage.setMark("线上续课");
			lessonPackage.setStart_date(create_time);
			lessonPackage.setEnd_date(create_time);
			lessonPackage.setCreate_time(create_time);
			lessonPackage.setNick_name("自助");

			int res =  dao.insertLessonPackage(lessonPackage);
			if(res == 1){
				loginService.renewLessonRemind(student_name,studio,campus,subject,(float)coins);
			}

		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	@RequestMapping("/buyCard")
	@ResponseBody
	public String buyCard(String gift_id, String student_name, String subject, String openid){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
		String create_time = df.format(new Date());

		try {
			List<User> users =dao.getUser(openid);
			User user = users.get(0);
			String studio = user.getStudio();
			String campus = user.getCampus();

			List<GiftList> giftLists = dao.getGiftListById(gift_id);
			GiftList giftList = giftLists.get(0);
			Float price = giftList.getPrice();
			String mark = giftList.getMark();
			String type = giftList.getType();
			String uuid = giftList.getUuids();
			Integer coins = giftList.getCoins();

			Calendar cal = Calendar.getInstance();
			try {
				cal.setTime(df.parse(create_time));
			} catch (ParseException e) {
				e.printStackTrace();
			}
			cal.add(cal.DATE,coins);
			String expired_time = df.format(cal.getTime());


			Card card = new Card();
			card.setStudio(studio);
			card.setCampus(campus);
			card.setSubject(subject);
			card.setStudent_name(student_name);
			card.setMark(mark);
			card.setType(type);
			card.setUuid(uuid);
			card.setStart_date(create_time);
			card.setEnd_date(expired_time);
			card.setCreate_time(create_time);
			card.setPrice(price);
			card.setGift_id(Integer.parseInt(gift_id));

			dao.insertCard(card);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	@RequestMapping("/getMerchantByAppid")
	@ResponseBody
	public List getMerchantByAppid(String appid){
		List list = null;
		try {
			list = dao.getMerchantByAppid(appid);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取学生的课包记录
	@RequestMapping("/getLessonPackageByStudent")
	@ResponseBody
	public List getLessonPackageByStudent(String student_name,String openid,String subject){
		List list = null;
		try {
			list = loginService.getLessonPackageByStudent(student_name,openid,subject);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getLessonPackage")
	@ResponseBody
	public List getLessonPackage(String student_name,String studio,String openid,String subject,String search_type,String duration_time){
		List list = null;
		try {
			list = loginService.getLessonPackage(student_name,studio,subject,search_type,duration_time,openid);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取学生的课程数
	@RequestMapping("/getLessonByNameSubject")
	@ResponseBody
	public List getLessonByNameSubject(String student_name,String studio,String subject,String openid){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			list = loginService.getLessonByNameSubject(student_name,studio,subject,campus);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取全部
	@RequestMapping("/getLesson")
	@ResponseBody
	public List getLesson(String studio,String student_name,String subject,String openid){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			list = loginService.getLesson(studio,student_name,subject,campus);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getLessonHead")
	@ResponseBody
	public List getLessonHead(String studio,String student_name,String subject,String openid,String month_date){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			list = loginService.getLessonHead(studio,student_name,subject,campus,month_date);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取全部
	@RequestMapping("/getLessonByPage")
	@ResponseBody
	public List getLessonByPage(String studio,String student_name,String subject,String openid,Integer page){
		List list = null;
		try {
			list = loginService.getLessonByPage(studio,student_name,subject,openid,page);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取全部
	@RequestMapping("/updateLessonRelated")
	@ResponseBody
	public int updateLessonRelated(String id, Integer related_id, String openid,String type){
		int  result = 0;
		try {
			result = loginService.updateLessonRelated(id,related_id,openid,type);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return result;
	}

	//	获取全部
	@RequestMapping("/getTipsDataUrl")
	@ResponseBody
	public List getTipsDataUrl(String studio,Integer left_amount,String subject,String openid,String type,String month_date){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			list = loginService.getTipsDataUrl(studio,left_amount,subject,campus,type,month_date);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getGoneStudent")
	@ResponseBody
	public List getGoneStudent(String studio,String openid){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			list = loginService.getGoneStudent(studio,campus);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getStandings")
	@ResponseBody
	public List getStandings(String openid, String student_name, String subject,Integer page){
		List list = null;
		try {
			list = loginService.getStandings(openid,student_name,subject,page);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getAbnormalStudent")
	@ResponseBody
	public List getAbnormalStudent(String studio,String openid,String type){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			list = loginService.getAbnormalStudent(studio,campus,type);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取全部
	@RequestMapping("/getLessonInName")
	@ResponseBody
	public List getLessonInName(String studio,String student_name,Integer page,String subject,String openid){
		List list = null;
		try {
			list = loginService.getLessonInName(studio,student_name,page,subject,openid);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取商品列表
	@RequestMapping("/getSubGoods")
	@ResponseBody
	public List getSubGoods(String goods_id,String goods_type){
		List list = null;
		try {
			list = loginService.getSubGoods(goods_id,goods_type);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取商品列表
	@RequestMapping("/getGoodsList")
	@ResponseBody
	public List getGoodsList(String studio,Integer page,String openid,String content,String type,String goods_type){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			list = loginService.getGoodsList(studio,page,campus,content,type,goods_type,openid);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getGoodsListById")
	@ResponseBody
	public List getGoodsListById(String goods_id){
		List list = null;
		try {
			list = loginService.getGoodsListById(goods_id);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取团购列表
	@RequestMapping("/getGroupBuy")
	@ResponseBody
	public List getGroupBuy(String studio,String goods_id){
		List list = null;
		try {
			list = loginService.getGroupBuy(studio,goods_id);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取全部
	@RequestMapping("/getRating")
	@ResponseBody
	public List getRating(String studio,String student_name,Integer page,String subject,String openid){
		List list = null;
		try {
			list = loginService.getRating(studio,student_name,page,subject,openid);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取广告
	@RequestMapping("/getUuidByTarget")
	@ResponseBody
	public List getUuidByTarget(String class_target,String openid){
		List list = null;
		try {
			list = loginService.getUuidByTarget(class_target,openid);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取账本
	@RequestMapping("/getBook")
	@ResponseBody
	public List getBook(String studio,String dimension,String openid){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			list = loginService.getBook(studio,dimension,campus);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取账本明细
	@RequestMapping("/getBookDetail")
	@ResponseBody
	public List getBookDetail(String studio, String create_time, String type,String start_date){
		List list = null;
		try {
			list = loginService.getAccountBookDetail(studio,create_time,type,start_date);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/searchBookDetail")
	@ResponseBody
	public List searchBookDetail(String studio, String value, String type){
		List list = null;
		try {
			list = loginService.searchBookDetail(studio,value,type);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取奖状
	@RequestMapping("/getCertificate")
	@ResponseBody
	public List getCertificate(String studio,String student_name){
		List list = null;
		try {
			list = loginService.getCertificate(studio,student_name);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取奖状
	@RequestMapping("/getPaycode")
	@ResponseBody
	public List getPaycode(String student_name){
		List list = null;
		try {
			list = loginService.getPaycode(student_name);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取课程体系
	@RequestMapping("/getClassSys")
	@ResponseBody
	public List getClassSys(String class_target,String studio,Integer page,String openid){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			list = loginService.getClassSys(class_target,studio,page,campus);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getWebsite")
	@ResponseBody
	public List getWebsite(String openid){
		List list = null;
		try {
			List<User> users = dao.getUser(openid);
			User user = users.get(0);
			String studio = user.getCampus();
			String campus = user.getCampus();
			list = loginService.getWebsite(studio,campus);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	// 获取相册
	@RequestMapping("/getAlbum")
	@ResponseBody
	public List getAlbum(String student_name,String openid,Integer page,String type){
		List list = null;
		try {
			list = loginService.getAlbum(student_name,openid,page,type);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

    @RequestMapping("/getDashboard")
    @ResponseBody
    public List getDashboard(String studio,String openid){
        List list = null;
        try {
			if("o25ly6whIE5oBYdDjc2M4afnxQmU".equals(openid)){
				list = dao.getDashboardAll();
			}else {
				list = dao.getDashboard(studio);
			}
        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

	@RequestMapping("/getExhibition")
	@ResponseBody
	public List getExhibition(String openid,String type,Integer page){
		List list = null;
		try {
			list = loginService.getExhibition(openid,type,page);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getExhibitionRank")
	@ResponseBody
	public List getExhibitionRank(String openid,String type){
		List list = null;
		try {
			list = loginService.getExhibitionRank(openid,type);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/updateCityByStudio")
	@ResponseBody
	public int updateCityByStudio(String studio,String city) {
		int result = 0;
		try {
			result = dao.updateCityByStudio(studio,city);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return result;
	}

	@RequestMapping("/updateSubjectByStudio")
	@ResponseBody
	public int updateSubjectByStudio(String studio,String subject) {
		int result = 0;
		try {
			result = dao.updateSubjectByStudio(studio,subject);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return result;
	}

	//	获取主页
	@RequestMapping("/getHome")
	@ResponseBody
	public List getHome(String studio,String openid){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			list = loginService.getHome(studio,campus);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}


	//	获取全部
	@RequestMapping("/getMessageClient")
	@ResponseBody
	public List getMessageClient(String student_name){
		List list = null;
		try {
			list = loginService.getMessageClient(student_name);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取课程表
	@RequestMapping("/getSchedule")
	@ResponseBody
	public List getSchedule(String date_time,String studio,String subject,String openid){
		List list = null;
		try {
			list = loginService.getSchedule(date_time,studio,subject,openid);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getTodayClasses")
	@ResponseBody
	public List getTodayClasses(String date_time, String studio, String openid){
		List list = null;
		try {
			list = loginService.getTodayClasses(date_time,studio,openid);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getClassByDate")
	@ResponseBody
	public List getClassByDate(String date_time,String studio,String subject,String openid){
		List list = null;
		try {
			list = loginService.getClassByDate(date_time,studio,subject,openid);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取课程表
	@RequestMapping("/getScheduleByClass")
	@ResponseBody
	public List getScheduleByClass(String date_time,String duration,String studio,String class_number,String subject,String openid){
		List list = null;
		try {
			list = loginService.getScheduleByClass(date_time,duration,studio,class_number,subject,openid);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getScheduleByClassRepeat")
	@ResponseBody
	public List getScheduleByClassRepeat(String date_time, Integer dayofweek, String duration, String class_number, String subject, String openid){
		List list = null;
		try {
			list = loginService.getScheduleByClassRepeat(date_time,dayofweek,duration,class_number,subject,openid);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取课程表
	@RequestMapping("/updateRemind")
	@ResponseBody
	public int updateRemind(String id ,String openid){

		int result = 0;
		try {
			List<User> list_user = dao.getUser(openid);
			String studio = list_user.get(0).getStudio();

			List<Arrangement> arrangements = dao.getArrangementById(studio,Integer.parseInt(id));
			Arrangement arrangement = arrangements.get(0);
			int remind = 1;
			int remind_get = arrangement.getRemind();
			if(remind_get == 1){
				remind = 0;
			}
			result =dao.updateRemind(id,remind);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return result;
	}

	@RequestMapping("/updateRemindByRepeat")
	@ResponseBody
	public int updateRemindByRepeat(String openid,String type,String content){

		int result = 0;
		try {
			List<User> users = dao.getUser(openid);
			User user = users.get(0);
			String studio = user.getStudio();
			String campus = user.getCampus();

			Integer is_repeat = 0;
			if("寒暑假".equals(type)){
				is_repeat = 1;
			}

			Integer remind = 0;
			if("开".equals(content)){
				remind = 1;
			}

			result =dao.updateRemindByRepeat(studio,campus,is_repeat,remind);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return result;
	}

	//	获取课程表
	@RequestMapping("/getScheduleDetail")
	@ResponseBody
	public List getScheduleDetail(String weekDay,String duration,String studio,String class_number,String subject,String openid){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			list = loginService.getScheduleDetail(Integer.parseInt(weekDay),duration,studio,class_number,subject,campus);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取范画
	@RequestMapping("/getModel")
	@ResponseBody
	public List getModel(String studio,Integer page,String openid){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			list = loginService.getModel(studio,page,campus);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getCommunicateRecordAllTeacher")
	@ResponseBody
	public List getCommunicateRecordAllTeacher(String openid){
		List list = null;
		try {
			List<User> users = dao.getUser(openid);
			User user = users.get(0);
			String studio = user.getStudio();
			String campus = user.getCampus();
			list = dao.getCommunicateRecordAllTeacher(studio,campus);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getCommunicateRecord")
	@ResponseBody
	public List getCommunicateRecord(String studio,Integer page,String openid){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			list = loginService.getCommunicateRecord(studio,page,campus);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getCommunicateLike")
	@ResponseBody
	public List getCommunicateLike(String studio,String item,String openid){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			list = loginService.getCommunicateLike(studio,item,campus);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getCommunicateByStudent")
	@ResponseBody
	public List getCommunicateByStudent(String studio,String student_name,String openid){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			list = loginService.getCommunicateByStudent(studio,campus,student_name);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取妈妈分享
	@RequestMapping("/getMamaShare")
	@ResponseBody
	public List getMamaShare(Integer page){
		List list = null;
		try {
			list = loginService.getMamaShare(page);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}


	//	获取教程列表
	@RequestMapping("/getCourseList")
	@ResponseBody
	public List getCourseList(String studio,Integer page){
		List list = null;
		try {
			list = loginService.getCourseList(studio,page);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取教程列表
	@RequestMapping("/getCourseDetail")
	@ResponseBody
	public List getCourseDetail(String studio,String class_name,Integer page){
		List list = null;
		try {
			list = loginService.getCourseDetail(studio,class_name,page);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}


	//	获取全部
	@RequestMapping("/getCommentLikeStudent")
	@ResponseBody
	public List getCommentLikeStudent(String openid,String content,String duration,String class_target_bak){
		List list = null;
		try {
			list = loginService.getCommentLikeStudent(openid,content,duration,class_target_bak);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取全部
	@RequestMapping("/getSignUp")
	@ResponseBody
	public List getSignUp(String student_name,String studio,String subject,String openid){
		List list = null;
		try {
			list = loginService.getSignUp(student_name,studio,subject,openid);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取全部
	@RequestMapping("/getSignCountByMonth")
	@ResponseBody
	public List getSignCountByMonth(String studio,String subject,String campus,String student_name){
		List list = null;
		try {
			list = loginService.getSignCountByMonth(studio,subject,campus,student_name);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getSignUpByStudentPage")
	@ResponseBody
	public List getSignUpByStudentPage(String student_name,String subject,String openid,Integer page){
		List list = null;
		try {
			list = loginService.getSignUpByStudentPage(student_name,subject,openid,page);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getSignUpByBetween")
	@ResponseBody
	public List getSignUpByBetween(String student_name,String subject,String openid,String duration_time){
		List list = null;
		try {
			list = loginService.getSignUpByBetween(student_name,subject,openid,duration_time);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getLeaveByBetween")
	@ResponseBody
	public List getLeaveByBetween(String student_name,String subject,String openid,String duration_time){
		List list = null;
		try {
			list = loginService.getLeaveByBetween(student_name,subject,openid,duration_time);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取全部
	@RequestMapping("/getStudentByTeacher")
	@ResponseBody
	public List getStudentByTeacher(String type,String openid,String duration_time,Integer page,String class_number,String campus){
		List list = null;
		try {
			list = loginService.getStudentByTeacher(type,openid,duration_time,page,class_number,campus);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getAnalyzeDetail")
	@ResponseBody
	public List getAnalyzeDetail(String studio,String dimension,String openid,String date_time,String duration_time){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			list = loginService.getAnalyzeDetail(studio,dimension,campus,date_time,duration_time);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getAnalyzeDetailWeek")
	@ResponseBody
	public List getAnalyzeDetailWeek(String studio,String type,String weekday,String campus,String subject){
		List list = null;
		try {
			list = loginService.getAnalyzeDetailWeek(studio,type,weekday,campus,subject);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getClassNote")
	@ResponseBody
	public List getClassNote(String subject,String studio,String student_name){
		List list = null;
		try {
			list = dao.getClassNote(subject,studio,student_name);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getAnnouncement")
	@ResponseBody
	public List getAnnouncement(String openid){
		List list = null;
		List<User> list_user = dao.getUser(openid);
		String studio = list_user.get(0).getStudio();
		String campus = list_user.get(0).getCampus();
		try {
			list = dao.getAnnouncement(studio,campus);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}


	//	获取全部
	@RequestMapping("/getGift")
	@ResponseBody
	public List getGift(String student_name,String openid,Integer coupon_type){
		List list = null;
		try {
			list = loginService.getGift(student_name,openid,coupon_type);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取礼物清单
	@RequestMapping("/getGiftList")
	@ResponseBody
	public List getGiftList(String openid){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String studio = list_user.get(0).getStudio();
			String campus = list_user.get(0).getCampus();
			list = loginService.getGiftList(studio,campus);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	按场景获取礼物清单
	@RequestMapping("/getGiftListByCouponType")
	@ResponseBody
	public List getGiftListByCouponType(String openid,Integer coupon_type){
		List list = null;
		try {
			String studio = null;
			String campus = null;
			if(4 == coupon_type){
				List<RestaurantUser> restaurantUsers = dao.getRestaurantUserByOpenid(openid);
				RestaurantUser restaurantUser = restaurantUsers.get(0);
				studio = restaurantUser.getRestaurant();
				campus = restaurantUser.getRestaurant();
			}else{
				List<User> users = dao.getUser(openid);
				User user = users.get(0);
				studio = user.getStudio();
				campus = user.getCampus();
			}

			list = loginService.getGiftListByCouponType(studio,campus,coupon_type);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//获取得券名单
	@RequestMapping("/getGiftByGiftId")
	@ResponseBody
	public List getGiftByGiftId(String gift_id,String openid){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String studio = list_user.get(0).getStudio();
			String campus = list_user.get(0).getCampus();
			list = loginService.getGiftByGiftId(gift_id,studio,campus);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取请假记录
	@RequestMapping("/getLeaveRecord")
	@ResponseBody
	public List getLeaveRecord(String student_name,String studio,String leave_type,String subject,String openid){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			list = loginService.getLeaveRecord(student_name,studio,leave_type,subject,campus);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}


	@RequestMapping("/getCommentByDateDuration")
	@ResponseBody
	public List getCommentByDateDuration(String student_name,String studio,String date_time,String duration,String openid){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			list = dao.getCommentByDateDuration(student_name,studio,date_time,duration,campus,"课评");
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getPostComment")
	@ResponseBody
	public List getPostComment(String post_id){
		List list = null;
		try {
			list = loginService.getPostComment(post_id);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getLeaveMessage")
	@ResponseBody
	public List getLeaveMessage(String studio,String type){
		List list = null;
		try {
			list = loginService.getLeaveMessage(studio,type);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getPostLikeByOpenid")
	@ResponseBody
	public List getPostLike(String post_id,String openid){
		List list = null;
		try {
			list = dao.getPostLikeByOpenid(post_id,openid);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取全部
	@RequestMapping("/getArrangement")
	@ResponseBody
	public List getArrangement(String studio,Integer dayofweek,String date,String subject,String openid,String student_name){
		List list = null;
		try {
			list = loginService.getArrangement(studio,dayofweek,date,subject,openid,student_name);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getPointsRecordByMonth")
	@ResponseBody
	public List getPointsRecordByMonth(String type, String openid, String student_name, String subject, String month){
		List list = null;
		try {
			list = loginService.getPointsRecordByMonth(type,openid,student_name,subject,month);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getClassStudent")
	@ResponseBody
	public List getClassStudent(String studio,String campus,String type,String subject,String date_time){
		List list = null;
		try {
			list = loginService.getClassStudent(studio,campus,type,subject,date_time);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getTodaySchedule")
	@ResponseBody
	public List getTodaySchedule(String studio,Integer dayofweek,String date,String subject,String openid){
		List list = null;
		try {
			list = loginService.getTodaySchedule(studio,dayofweek,date,subject,openid);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取全部
	@RequestMapping("/changeClass")
	@ResponseBody
	public String changeClass(String studio,Integer changeday,String duration,String class_number,Integer weekday,String subject,String openid){
		String result=null;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			 result = loginService.changeClass(studio,changeday,duration,class_number,weekday,subject,campus);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return result;
	}

	//	获取全部
	@RequestMapping("/modifySignUpRecord")
	@ResponseBody
	public String modifySignUpRecord(String id,String content,String type){
		try {
			List<SignUp> signUps = dao.getSignUpById(id);
			SignUp signUp = signUps.get(0);
			if("备注".equals(type)) {
				signUp.setMark(content);
			}else if("课时".equals(type)){
				signUp.setCount(Float.parseFloat(content));
			}else if("老师".equals(type)){
				signUp.setTeacher(content);
			}else if("课包".equals(type)){
				signUp.setPackage_id(content);
			}
			dao.updateSignUpDetail(signUp);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	@RequestMapping("/updateGoodsList")
	@ResponseBody
	public String updateGoodsList(String goods_id,String content,String type){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
		String create_time = df.format(new Date());

		try {
			List<GoodsList> goodsLists = dao.getGoodsListById(goods_id);
			GoodsList goodsList = goodsLists.get(0);

			if("goods_intro".equals(type)){
				goodsList.setGoods_intro(content);
			}else if("goods_name".equals(type)){
				goodsList.setGoods_name(content);
			}else if("price_list".equals(type)){
				goodsList.setPrice_list(content);
			}else if("uuids".equals(type)){
				goodsList.setUuids(content);
			}else if("pay_type".equals(type)){
				int new_pay_type = 1;
				int pay_type = goodsList.getPay_type();
				if(pay_type == 1){
					new_pay_type = 0;
				}
				goodsList.setPay_type(new_pay_type);
			}else if("goods_price".equals(type)){
				goodsList.setGoods_price(Float.parseFloat(content));
			}else if("group_price".equals(type)){
				goodsList.setGroup_price(Float.parseFloat(content));
			}

			dao.updateGoodsList(goodsList);

		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	//	获取详情页
	@RequestMapping("/getDetails")
	@ResponseBody
	public List getDetails(Integer id){
		List list = null;
		try {
			list = loginService.getDetails(id);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取详情页
	@RequestMapping("/getDetailsUrlByDate")
	@ResponseBody
	public List getDetailsUrlByDate(String studio, String duration, String student_name, String date_time,String openid,String class_target_bak){
		List list = null;
		try {
			list = loginService.getDetailsUrlByDate(studio,duration,student_name,date_time,openid,class_target_bak);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取用户
	@RequestMapping("/getOpenidByNick")
	@ResponseBody
	public List getOpenidByNick(String student_name,String studio){
		List list = null;
		try {
			list = loginService.getOpenidByNick(student_name,studio);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取用户
	@RequestMapping("/getUser")
	@ResponseBody
	public List getUser(String openid){
		List list = null;
		try {
			list = loginService.getUser(openid);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getUserByUserType")
	@ResponseBody
	public List getUserByUserType(String user_type){
		List list = null;
		try {
			list = dao.getUserByUserType(user_type);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getCard")
	@ResponseBody
	public List getCard(String studio, String campus, String student_name,String subject){
		List list = null;
		try {
			list = loginService.getCard(studio,campus,student_name,subject);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getCardByStudent")
	@ResponseBody
	public List getCardByStudent(String studio, String campus, String student_name){
		List list = null;
		try {
			list = loginService.getCardByStudent(studio,campus,student_name);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getCardRecord")
	@ResponseBody
	public List getCardRecord(String openid,String student_name, String card_id,String subject){
		List list = null;
		try {
			list = loginService.getCardRecord(openid,student_name,card_id,subject);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getCardRecordByBetween")
	@ResponseBody
	public List getCardRecordByBetween(String student_name, String card_id, String subject, String openid, String duration_time){
		List list = null;
		try {
			list = loginService.getCardRecordByBetween(student_name,card_id,subject,openid,duration_time);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取用户
	@RequestMapping("/getUserByOpenid")
	@ResponseBody
	public List getUserByOpenid(String openid){
		List list = null;
		try {
			list = loginService.getUserByOpenid(openid);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取新用户
	@RequestMapping("/getNewUserByPage")
	@ResponseBody
	public List getNewUserByPage(String openid,Integer page,String type,String teacher){
		List list = null;
		if(teacher == null || teacher.isEmpty() || "undefined".equals(teacher)){
			teacher = "全部";
		}
		try {
			list = loginService.getNewUserByPage(openid,page,type,teacher);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取用户
	@RequestMapping("/getUserByNickName")
	@ResponseBody
	public List getUserByNickName(String nickName){
		List list = null;
		try {
			list = loginService.getUserByNickName(nickName);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取用户
	@RequestMapping("/getUserByStudio")
	@ResponseBody
	public List getUserByStudio(String studio,String openid){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			list = loginService.getUserByStudio(studio,campus);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取用户
	@RequestMapping("/getLessonByStudio")
	@ResponseBody
	public List getLessonByStudio(String studio){
		List list = null;
		try {
			list = loginService.getLessonByStudio(studio);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getLessonByType")
	@ResponseBody
	public List getLessonByType(String openid,String type,String content){
		List list = null;
		try {
			list = loginService.getLessonByType(openid,type,content);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取校区
	@RequestMapping("/getCampusByStudio")
	@ResponseBody
	public List getCampusByStudio(String studio){
		List list = null;
		try {
			list = dao.getCampusByStudio(studio);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getAllUserByStudio")
	@ResponseBody
	public List getAllUserByStudio(String studio){
		List list = null;
		try {
			list = loginService.getAllUserByStudio(studio);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getUserByRole")
	@ResponseBody
	public List getUserByRole(String role){
		List list = null;
		try {
			list = loginService.getUserByRole(role);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getUserByOpenidQr")
	@ResponseBody
	public List getUserByOpenidQr(String openid_qr,Integer page,String type){
		List list = null;
		try {
			list = loginService.getUserByOpenidQr(openid_qr,page,type);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getUserByOpenidQrAll")
	@ResponseBody
	public List getUserByOpenidQrAll(){
		List list = null;
		try {
			list = loginService.getUserByOpenidQrAll();
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getAllUserByStudioByPage")
	@ResponseBody
	public List getAllUserByStudioByPage(String studio,Integer page){
		List list = null;
		try {
			list = loginService.getAllUserByStudioByPage(studio,page);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取用户
	@RequestMapping("/getUserByStudent")
	@ResponseBody
	public List getUserByStudent(String student_name,String openid){
		List list = null;
		try {
			List<User> users = dao.getUser(openid);
			User user = users.get(0);
			String studio = user.getStudio();
			String campus = user.getCampus();
			list = dao.getUserByStudent(student_name,studio,campus);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getBossByStudio")
	@ResponseBody
	public List getBossByStudio(String studio){
		List list = null;
		try {
			list = dao.getBossByStudio(studio);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取用户
	@RequestMapping("/getUserByNickStudio")
	@ResponseBody
	public List getUserByNickStudio(String nick_name,String studio){
		List list = null;
		try {
			if("校长".equals(nick_name)){
				nick_name = "boss";
			}else if("老师".equals(nick_name)){
				nick_name = "teacher";
			}else if("家长".equals(nick_name)){
				nick_name = "client";
			}

			list = loginService.getUserByNickStudio(nick_name,studio);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getUserByNickStudioEq")
	@ResponseBody
	public List getUserByNickStudioEq(String nick_name,String studio){
		List list = null;
		try {
			list = dao.getUserByNickStudioEq(nick_name,studio);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取工作室列表
	@RequestMapping("/getStudio")
	@ResponseBody
	public List getStudio(String role){
		List list = null;
		try {
			list = loginService.getStudio(role);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取工作室列表
	@RequestMapping("/getClassNumbers")
	@ResponseBody
	public List getClassNumbers(String studio){
		List list = null;
		try {
			list = loginService.getClassNumbers(studio);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取课程列表
	@RequestMapping("/getArrangements")
	@ResponseBody
	public List getArrangements(String studio,String openid){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			list = loginService.getArrangements(studio,campus);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getArrangementByRepeatType")
	@ResponseBody
	public List getArrangementByRepeatType(String openid,Integer is_repeat){
		List list = null;
		try {
			List<User> users = dao.getUser(openid);
			User user = users.get(0);
			String studio = user.getStudio();
			String campus = user.getCampus();
			list = loginService.getArrangementByRepeatType(studio,campus,is_repeat);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getArrangementsByRepeat")
	@ResponseBody
	public List getArrangementsByRepeat(String studio,String openid){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			list = loginService.getArrangementsByRepeat(studio,campus);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getArrangementClassType")
	@ResponseBody
	public Integer getArrangementClassType(String studio,String openid){
		Integer class_type = 0;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			List<Arrangement> arrangements = dao.getArrangements(studio,campus);
			Arrangement arrangement = arrangements.get(0);
			class_type = arrangement.getClass_type();
		} catch (Exception e) {
			e.printStackTrace();
		}
		return class_type;
	}


	//	获取课程列表
	@RequestMapping("/getArrangementsByDate")
	@ResponseBody
	public List getArrangementsByDate(String studio,String date_time,String openid){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			list = loginService.getArrangementsByDate(studio,date_time,campus);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取奖状名
	@RequestMapping("/getCertificateModelName")
	@ResponseBody
	public List getCertificateModel(){
		List list = null;
		try {
			list = loginService.getCertificateModelName();
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取奖状模板
	@RequestMapping("/getCertificateModel")
	@ResponseBody
	public List getCertificateModel(String class_name){
		System.out.printf("class:" + class_name);
		List list = null;
		try {
			list = loginService.getCertificateModel(class_name);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取奖状模板
	@RequestMapping("/getFrameModel")
	@ResponseBody
	public List getFrameModel(String studio,Integer page,String class_target,String openid){
		List list = null;
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			list = loginService.getFrameModel(studio,page,class_target,campus);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	//	获取订单
	@RequestMapping("/getAllOrderByType")
	@ResponseBody
	public List getAllOrderByType(String openid,String type,Integer page){
		List list = null;
		try {
			list = loginService.getAllOrderByType(openid,type,page);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getOrderByStudioLike")
	@ResponseBody
	public List getOrderByStudioLike(String openid,String content){
		List list = null;
		try {
			list = loginService.getOrderByStudioLike(openid,content);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getOrderByGoodsId")
	@ResponseBody
	public List getOrderByGoodsId(String goods_id,String type){
		List list = null;
		try {
			list = loginService.getOrderByGoodsId(goods_id,type);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getOrderById")
	@ResponseBody
	public List getOrderById(String id){
		List list = null;
		try {
			list = loginService.getOrderById(id);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/lessonTransferById")
	@ResponseBody
	public int lessonTransferById(String from_id,String to_id,Float trans_count,String openid ){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
		String create_time = df.format(new Date());
		List<User> users = dao.getUser(openid);
		User user = users.get(0);
		String studio = user.getStudio();
		String campus = user.getCampus();
		String nick_name = user.getNick_name();

		//被转
		List<Lesson> from_lessons = dao.getLessonById(from_id);
		Lesson from_lesson = from_lessons.get(0);
		String from_subject = from_lesson.getSubject();
		String from_student = from_lesson.getStudent_name();
		loginService.updateMinusLesson(from_student,studio,trans_count,from_subject,campus);
		//转让
		List<Lesson> to_lessons = dao.getLessonById(to_id);
		Lesson to_lesson = to_lessons.get(0);
		String to_subject = to_lesson.getSubject();
		String to_student = to_lesson.getStudent_name();
		Float total_amount_get = to_lesson.getTotal_amount();
		Float left_amount_get = to_lesson.getLeft_amount();
		to_lesson.setTotal_amount(total_amount_get + trans_count);
		to_lesson.setLeft_amount(left_amount_get + trans_count);
		dao.updateLesson(to_lesson);

		// 转出的签到记录
		SignUp signUp = new SignUp();
		signUp.setStudent_name(from_student);
		signUp.setSubject(from_subject);
		signUp.setMark("课时转让到"+to_student+"("+to_subject+")");
		signUp.setStudio(studio);
		signUp.setCampus(campus);
		signUp.setSign_time(create_time);
		signUp.setCount(trans_count);
		signUp.setTeacher(nick_name);
		signUp.setCreate_time(create_time);
		signUp.setDuration("00:00:00");
		signUp.setClass_number("无班号");
		signUp.setPackage_id("0");
		signUp.setClass_id("0");
		loginService.insertSignUp(signUp);

		// 转出的课包记录
		LessonPackage lessonPackage = new LessonPackage();
		lessonPackage.setStudent_name(to_student);
		lessonPackage.setMark("课时转让自"+ from_student + "("+ from_subject + ")");
		lessonPackage.setStart_date(create_time);
		lessonPackage.setEnd_date(create_time);
		lessonPackage.setCampus(campus);
		lessonPackage.setStudio(studio);
		lessonPackage.setSubject(to_subject);
		lessonPackage.setCreate_time(create_time);
		lessonPackage.setNick_name(nick_name);
		lessonPackage.setAll_lesson(trans_count);
		lessonPackage.setGive_lesson(0.0f);
		lessonPackage.setTotal_money(0.0f);
		lessonPackage.setDiscount_money(0.0f);
		dao.insertLessonPackage(lessonPackage);

		return 1;
	}

	@RequestMapping("/getPptMenuById")
	@ResponseBody
	public List getPptMenuById(String id){
		List list = null;
		try {
			list = loginService.getPptMenuById(id);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getDepartureByOpenid")
	@ResponseBody
	public List getDepartureByOpenid(String openid){
		List list = null;
		try {
			list = loginService.getDepartureByOpenid(openid);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getExaminationByStudentName")
	@ResponseBody
	public List getExaminationByStudentName(String openid,String type){
		List list = null;
		try {
			List<User> users = dao.getUser(openid);
			User user = users.get(0);
			String studio = user.getStudio();
			String campus = user.getCampus();
			String role = user.getRole();
			String student_name = "all";
			if("client".equals(role)){
				student_name = user.getStudent_name();
			}

			list = loginService.getExaminationByStudentName(studio,campus,student_name,type);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getLibraryByMenuId")
	@ResponseBody
	public List getLibraryByMenuId(String menu_id){
		List list = null;
		try {
			list = dao.getLibraryByMenuId(menu_id);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}

	@RequestMapping("/getPptMenu")
	@ResponseBody
	public List getPptMenu(String openid,Integer page,String category,String type){
		List list = null;
		try {
			list = loginService.getPptMenu(openid,page,category,type);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return list;
	}


	//	获取详情页
	@RequestMapping("/deleteComment")
	@ResponseBody
	public int deleteComment(Integer id,String role,String studio,String openid){
		try {
			List<User> list = dao.getUser(openid);
			String studio_get = list.get(0).getStudio();

			if ( studio_get.equals(studio)) {
				loginService.deleteComment(id,role,studio,openid);
			}else {
				logger.error("it's not your studio, could not delete!");
			}
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	@RequestMapping("/updateVideoTop")
	@ResponseBody
	public int updateVideoTop(Integer id){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String update_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		try {
			dao.updateVideoTop(id,update_time);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	//	获取详情页
	@RequestMapping("/deleteBookDetail")
	@ResponseBody
	public int deleteBookDetail(Integer id,String role,String studio,String openid){
		try {
			List<User> list = dao.getUser(openid);
			String studio_get = list.get(0).getStudio();

			if (studio_get.equals(studio)) {
				dao.deleteBookDetail(id,studio);
			}else {
				logger.error("it's not your studio, could not delete!");
			}
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	@RequestMapping("/deleteCommunicateRecord")
	@ResponseBody
	public int deleteCommunicateRecord(Integer id){
		try {
			dao.deleteCommunicateRecord(id);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	@RequestMapping("/deleteCommunicateRecordByStudent")
	@ResponseBody
	public int deleteCommunicateRecordByStudent(String id){
		try {
			List<CommunicateRecord> communicateRecords = dao.getCommunicateById(id);
			CommunicateRecord communicateRecord = communicateRecords.get(0);
			String studio = communicateRecord.getStudio();
			String campus = communicateRecord.getCampus();
			String student_name = communicateRecord.getStudent_name();

			dao.deleteCommunicateRecordByStudent(student_name,studio,campus);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	@RequestMapping("/updateBookMark")
	@ResponseBody
	public int updateBookMark(Integer id,String data,String type){
		try {
			if("时间".equals(type)){
				dao.updateBookCreateTime(id,data);
			}else if("备注".equals(type)){
				dao.updateBookMark(id,data);
			}else if("金额".equals(type)){
				dao.updateBookAmount(id,data);
			}
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	@RequestMapping("/deletePost")
	@ResponseBody
	public int deletePost(Integer id){
		try {
			dao.deletePost(id);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	@RequestMapping("/deleteDepartureRecord")
	@ResponseBody
	public int deleteDepartureRecord(Integer id){
		try {
			dao.deleteDepartureRecord(id);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	@RequestMapping("/deleteExamination")
	@ResponseBody
	public int deleteExamination(Integer id){
		try {
			dao.deleteExamination(id);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	@RequestMapping("/deletePostComment")
	@ResponseBody
	public int deletePostComment(Integer id){
		try {
			dao.deletePostComment(id);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	//	获取详情页
	@RequestMapping("/deleteUuids")
	@ResponseBody
	public int deleteUuids(Integer id,String role,String studio,String openid,String uuid){
		try {
			List<User> list = dao.getUser(openid);
			String studio_get = list.get(0).getStudio();

			if (studio_get.equals(studio)) {
				loginService.deleteUuids(id,role,studio,openid,uuid);
			}else {
				logger.error("it's not your studio, could not delete!");
			}
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	@RequestMapping("/deleteAlbum")
	@ResponseBody
	public int deleteAlbum(Integer id){
		try {
			dao.deleteAlbum(id);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

    @RequestMapping("/deleteDashboard")
    @ResponseBody
    public int deleteDashboard(Integer id){
        try {
            dao.deleteDashboard(id);
        } catch (Exception e) {
            e.printStackTrace();
            return 0;
        }
        return 1;
    }

	@RequestMapping("/deleteMerchant")
	@ResponseBody
	public int deleteMerchant(Integer id){
		try {
			dao.deleteMerchant(id);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	//	获取详情页
	@RequestMapping("/deleteMyOrder")
	@ResponseBody
	public int deleteMyOrder(String id){
		try {
			List<Order> orders = dao.getOrderById(id);
			Order order = orders.get(0);
			String group_role = order.getGroup_role();
			String leader_id = order.getLeader_id();
			String goods_id = order.getGoods_id();
			Float cut_price = order.getCut_price();
			String type = order.getType();

			dao.deleteMyOrder(id);

			if("简易团购".equals(type)){
				if("leader".equals(group_role)){
					dao.deleteGroupBuy(goods_id,leader_id,type);
				}

				if("follower".equals(group_role)){
					List<GoodsList> goodsLists = dao.getGoodsListById(goods_id);
					Float cut_step = goodsLists.get(0).getCut_step();
					Float cut_price_new = cut_price + cut_step;
					dao.modifyOrderCutPrice(goods_id,leader_id,cut_price_new);
				}
			}
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	//	获取详情页
	@RequestMapping("/deleteNote")
	@ResponseBody
	public int deleteNote(Integer id){
		try {
			dao.deleteNote(id);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	@RequestMapping("/deleteNotice")
	@ResponseBody
	public int deleteNotice(Integer id){
		try {
			dao.deleteNotice(id);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	@RequestMapping("/updateAnnouncement")
	@ResponseBody
	public String updateAnnouncement(HttpServletRequest request, HttpServletResponse response){
		String id = request.getParameter("id");
		String type = request.getParameter("type");
		String content = request.getParameter("content");

		try {
			List<Announcement> announcements = dao.getAnnouncementById(id);
			Announcement announcement = announcements.get(0);
			if("content".equals(type)){
				announcement.setContent(content);
			}else if("uuid".equals(type)){
				announcement.setUuid(content);
			}
			dao.updateAnnouncement(announcement);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "update successfully";
	}


	//	获取详情页
	@RequestMapping("/deleteUser")
	@ResponseBody
	public int deleteUser(Integer id){
		try {
			dao.deleteUser(id);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	@RequestMapping("/deleteGiftList")
	@ResponseBody
	public int deleteGiftList(Integer id){
		try {
			dao.deleteGiftList(id);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	@RequestMapping("/deleteCard")
	@ResponseBody
	public int deleteCard(Integer id){
		try {
			dao.deleteCard(id);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	@RequestMapping("/deleteCardRecord")
	@ResponseBody
	public int deleteCardRecord(Integer id){
		try {
			dao.deleteCardRecord(id);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}


	//	获取详情页
	@RequestMapping("/deliverMyOrder")
	@ResponseBody
	public int deliverMyOrder(String id,Integer status){
		try {
			dao.deliverMyOrder(id,status);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}



	//	获取详情页
	@RequestMapping("/deleteGoodsList")
	@ResponseBody
	public int deleteGoodsList(Integer id,String role,String studio,String openid){
		try {
			loginService.deleteGoodsList(id,role,studio,openid);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	@RequestMapping("/deleteGroupBuy")
	@ResponseBody
	public int deleteGroupBuy(String goods_id,String leader_id,String type){
		try {
			dao.deleteGroupBuy(goods_id,leader_id,type);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	//	获取详情页
	@RequestMapping("/deleteArrangement")
	@ResponseBody
	public int deleteArrangement(Integer id,String role,String studio,String openid,String duration,String weekday,String class_number,String subject){
		try {
			List<User> list = dao.getUser(openid);
			String studio_get = list.get(0).getStudio();

			if (studio_get.equals(studio)) {
				loginService.deleteArrangement(id,role,studio,openid);
				loginService.deleteScheduleByDate(Integer.parseInt(weekday),duration,studio,class_number,role,openid,subject);
			}else {
				logger.error("it's not your studio, could not delete!");
			}

		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	//	获取详情页
	@RequestMapping("/changeClassName")
	@ResponseBody
	public int changeClassName(String id,String openid,String content,String type){
		try {
			loginService.changeClassName(id,openid,content,type);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}


	//	获取详情页
	@RequestMapping("/deleteSignUpRecord")
	@ResponseBody
	public int deleteSignUpRecord(Integer id,String role,String studio,String openid){
		try {
			List<User> list = dao.getUser(openid);
			String studio_get = list.get(0).getStudio();

			if ( studio_get.equals(studio)) {
				loginService.deleteSignUpRecord(id,role,studio,openid);
			}else {
				logger.error("it's not your studio, could not delete!");
			}

		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	@RequestMapping("/deletePptMenu")
	@ResponseBody
	public int deletePptMenu(Integer id){
		try {
			dao.deletePptMenu(id);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	//	更新结课状态
	@RequestMapping("/updateSignUpEnding")
	@ResponseBody
	public int updateSignUpEnding(String student_name,String openid,String id,String ending_status,String create_time){
		try {
			loginService.updateSignUpEnding(student_name,openid,id,ending_status,create_time);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	@RequestMapping("/updateLeaveAllRecord")
	@ResponseBody
	public int updateLeaveAllRecord(String student_name,String studio,String role,String openid,String leave_type,String subject){
		try {
			List<User> list = dao.getUser(openid);
			String campus = list.get(0).getCampus();

			dao.updateLeaveAllRecord(student_name,studio,campus);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	@RequestMapping("/updateLeaveStatus")
	@ResponseBody
	public int updateLeaveStatus(String id,String type){
		try {
			List<Leave> leaves = dao.getLeaveRecordById(id);
			Leave leave = leaves.get(0);
			String student_name = leave.getStudent_name();
			String studio = leave.getStudio();
			String campus = leave.getCampus();
			String duration = leave.getDuration();
			String date_time = leave.getDate_time();
			String subject = leave.getSubject();
			String openid = null;
			String official_openid = null;
			try {
				List<User> users = dao.getUserByStudent(student_name,studio,campus);
				User user = users.get(0);
				openid = user.getOpenid();
				official_openid = user.getOfficial_openid();
			} catch (Exception e) {
//				throw new RuntimeException(e);
			}

			int status = 0;
			if("通过".equals(type)){
				status = 1;
				dao.updateLeaveStatus(id,status);

				// 向家长发通知
				try {
					String model ="{\"touser\":\"openid\",\"template_id\":\"-xjYNqqHMH3bXtlmTc7J8AXJtFilz-2fGuRT_D6SoqI\",\"appid\":\"wxa3dc1d41d6fa8284\",\"data\":{\"thing14\":{\"value\": \"AA\"},\"time4\":{\"value\": \"A1\"},\"thing9\":{\"value\": \"A1\"}},\"miniprogram\":{\"appid\":\"wxa3dc1d41d6fa8284\",\"pagepath\":\"/pages/index/index\"}}";
					String token = getToken("MOMO_OFFICIAL");
					String url_send = "https://api.weixin.qq.com/cgi-bin/message/template/send?access_token=" + token;
					if(official_openid != null){
						String[] official_list = official_openid.split(",");
						for(int j=0;j<official_list.length;j++){
							String official_openid_get = official_list[j];
							JSONObject queryJson = JSONObject.parseObject(model);
							queryJson.put("touser",official_openid_get);
							queryJson.getJSONObject("data").getJSONObject("thing14").put("value",student_name);
							queryJson.getJSONObject("data").getJSONObject("time4").put("value",date_time +" "+duration.split("-")[0]);
							queryJson.getJSONObject("data").getJSONObject("thing9").put("value",studio);
							queryJson.getJSONObject("miniprogram").put("pagepath","/pages/leaverecord/leaverecord?student_name=" + student_name + "&studio=" + studio + "&subject=" + subject + "&leave_type=" + "请假" + "&openid=" + openid);

							HttpUtil.sendPostJson(url_send,queryJson.toJSONString());
						}
					}

				} catch (Exception e) {
					e.printStackTrace();
				}
			}else if("不通过".equals(type)){
				status = 2;
				dao.updateLeaveStatus(id,status);
			}



		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	//	清空请假记录
	@RequestMapping("/deleteLeaveAllRecord")
	@ResponseBody
	public int deleteLeaveAllRecord(String student_name,String studio,String role,String openid,String leave_type,String subject){
		try {
			List<User> list = dao.getUser(openid);
			String studio_get = list.get(0).getStudio();

			if (studio_get.equals(studio)) {
				dao.deleteLeaveAllRecord(student_name, studio,leave_type,subject);
			}else {
				logger.error("it's not your studio, could not delete!");
			}
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	//	获取详情页
	@RequestMapping("/deleteGiftRecord")
	@ResponseBody
	public int deleteGiftRecord(Integer id,String role,String studio,String openid){
		try {
			List<User> list = dao.getUser(openid);
			String studio_get = list.get(0).getStudio();

			if ( studio_get.equals(studio)) {		
				loginService.deleteGiftRecord(id,role,studio,openid);
			}else {
				logger.error("it's not your studio, could not delete!");
			}

		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	@RequestMapping("/deletePointsRecordById")
	@ResponseBody
	public int deletePointsRecordById(Integer id,String type){

		try {
			if("删除".equals(type)){
				dao.deletePointsRecordById(id);
			}else if("撤回".equals(type)){
				List<Points> points_list = dao.getPointsRecordById(id);
				Points point = points_list.get(0);
				int points = Math.round(point.getPoints());
				String mark = points_list.get(0).getMark();

				String student_name = point.getStudent_name();
				String studio = point.getStudio();
				String subject = point.getSubject();
				String campus = point.getCampus();
				List<Lesson> lessons = dao.getLessonByNameSubject(student_name,studio,subject,campus);
				Lesson lesson = lessons.get(0);
				Integer points_get = lesson.getPoints();
				lesson.setPoints(points_get - points);
				dao.updateLessonPoint(lesson);
				dao.deletePointsRecordById(id);

				String[] list = mark.split("_");
				if(list.length==2){
					String gift_id = list[1];
					List<Gift> gifts =dao.getGiftByGiftIdStudent(gift_id,studio,campus,student_name);
					Gift gift = gifts.get(0);
					String record_id = gift.getId();
					dao.deleteGiftRecord(Integer.parseInt(record_id),studio);
				}
			}
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	//	获取详情页
	@RequestMapping("/deleteLeaveRecord")
	@ResponseBody
	public int deleteLeaveRecord(Integer id,String role,String studio,String openid){
		try {
			List<User> list = dao.getUser(openid);
			String studio_get = list.get(0).getStudio();
			if ( studio_get.equals(studio)) {
				dao.deleteLeaveRecord(id, studio);
			}else {
				logger.error("it's not your studio, could not delete!");
			}
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	@RequestMapping("/deleteSchedule")
	@ResponseBody
	public int deleteSchedule(Integer id,String role,String studio,String openid){
		try {
			List<User> list = dao.getUser(openid);
			String studio_get = list.get(0).getStudio();

			if ( studio_get.equals(studio)) {
				loginService.deleteSchedule(id,role,studio,openid);
			}else {
				logger.error("it's not your studio, could not delete!");
			}

		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	@RequestMapping("/cancelBook")
	@ResponseBody
	public int cancelBook(String studio,String student_name,String duration,String class_number,String subject,String openid,String add_date,String type){
		try {
			List<User> list = dao.getUser(openid);
			String campus = list.get(0).getCampus();
			if("约课".equals(type)){
				dao.cancelBook(add_date,duration,studio,class_number,subject,campus,student_name);
			}else if("请假".equals(type)){
				dao.cancelLeave(student_name,studio,subject,campus,add_date,duration);
			}

			// 通知选课老师
			SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
			Date date = sdf.parse(add_date);
			Calendar calendar = Calendar.getInstance();
			calendar.setTime(date);
			Integer weekDayChoose = 0;
			int weekDay = calendar.get(Calendar.DAY_OF_WEEK);
			if(weekDay == 1){
				weekDayChoose = 7;
			}else {
				weekDayChoose = weekDay -1;
			}
			String chooseLesson = "星期"+  weekDayChoose + "," + subject + "," + class_number + "," + duration ;
			List<User> users = dao.getUserByChooseLesson(chooseLesson,studio);
			for(int j=0;j<users.size();j++){
				User user = users.get(j);
				String openid_get = user.getOpenid();
				if("约课".equals(type)){
					sendBookCancel(openid_get,duration,student_name,add_date,class_number);
				}
			}
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	@RequestMapping("/confirmSchedule")
	@ResponseBody
	public int confirmSchedule(Integer id,String role,String studio,String openid){
		try {
			loginService.confirmSchedule(id,role,studio,openid);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	@RequestMapping("/insertAnnouncement")
	@ResponseBody
	public int insertAnnouncement(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		String openid = request.getParameter("openid");
		List<User> users = dao.getUser(openid);
		String campus = users.get(0).getCampus();
		String studio = users.get(0).getStudio();

		String content = request.getParameter("content");
		String title = request.getParameter("title");
		String uuid = request.getParameter("uuid");


		try {
			Announcement announcement = new Announcement();
			announcement.setCreate_time(create_time);
			announcement.setStudio(studio);
			announcement.setCampus(campus);
			announcement.setContent(content);
			announcement.setTitle(title);
			announcement.setUuid(uuid);
			dao.insertAnnouncement(announcement);

			List<User> users_all = dao.getUserByStudio(studio,campus);
			for(int i = 0;i < users_all.size(); i++){
				User user = users_all.get(i);
				String openid_get = user.getOpenid();
				sendNotice(openid_get,title,content);
			}

		} catch (Exception e) {
//			throw new RuntimeException(e);
		}

		return 1;

	}

	@RequestMapping("/insertExamination")
	@ResponseBody
	public int insertExamination(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		String openid = request.getParameter("openid");
		List<User> users = dao.getUser(openid);
		String campus = users.get(0).getCampus();
		String studio = users.get(0).getStudio();

		String student_name = request.getParameter("student_name");
		String subject = request.getParameter("subject");
		String title = request.getParameter("title");
		String score = request.getParameter("score");
		String uuid = request.getParameter("uuid");
		String type = request.getParameter("type");

		try {
			Examination examination = new Examination();
			examination.setCreate_time(create_time);
			examination.setStudio(studio);
			examination.setCampus(campus);
			examination.setStudent_name(student_name);
			examination.setSubject(subject);
			examination.setTitle(title);
			examination.setScore(Float.parseFloat(score));
			examination.setUuid(uuid);
			examination.setType(type);

			dao.insertExamination(examination);
		} catch (Exception e) {
//			throw new RuntimeException(e);
		}

		return 1;

	}

	@RequestMapping("/insertCard")
	@ResponseBody
	public int insertCard(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		String student_name = request.getParameter("student_name");
		String subject = request.getParameter("subject");
		String studio = request.getParameter("studio");
		String campus = request.getParameter("campus");
		String mark = request.getParameter("mark");
		String type = request.getParameter("type");
		String uuid = request.getParameter("uuid");
		String start_date = request.getParameter("start_date");
		String end_date = request.getParameter("end_date");
		String price = request.getParameter("price");
		String gift_id = request.getParameter("gift_id");
		if(gift_id == null || gift_id.isEmpty() || "undefined".equals(gift_id)){
			gift_id = "0";
		}

		try {
			Card card = new Card();
			card.setCreate_time(create_time);
			card.setStudio(studio);
			card.setCampus(campus);
			card.setSubject(subject);
			card.setStudent_name(student_name);
			card.setMark(mark);
			card.setType(type);
			card.setUuid(uuid);
			card.setStart_date(start_date);
			card.setEnd_date(end_date);
			card.setPrice(Float.parseFloat(price));
            card.setGift_id(Integer.parseInt(gift_id));

			dao.insertCard(card);
		} catch (Exception e) {
//			throw new RuntimeException(e);
		}

		return 1;

	}

	@RequestMapping("/insertCardRecord")
	@ResponseBody
	public int insertCardRecord(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		String student_name = request.getParameter("student_name");
		String subject = request.getParameter("subject");
		String mark = request.getParameter("mark");
		String card_id = request.getParameter("card_id");
		String duration = request.getParameter("duration");
		String date_time = request.getParameter("date_time");
		if(date_time == null || date_time.isEmpty() || "undefined".equals(date_time)){
			date_time = create_time;
		}
		String openid = request.getParameter("openid");
		List<User> users = dao.getUser(openid);
		User user_get = users.get(0);
		String studio = user_get.getStudio();
		String campus = user_get.getCampus();
		String nick_name = user_get.getNick_name();


		try {
			CardRecord cardRecord = new CardRecord();
			cardRecord.setCreate_time(date_time);
			cardRecord.setStudio(studio);
			cardRecord.setCampus(campus);
			cardRecord.setSubject(subject);
			cardRecord.setStudent_name(student_name);
			cardRecord.setMark(mark);
			cardRecord.setCard_id(card_id);
			cardRecord.setDuration(duration);
			cardRecord.setTeacher(nick_name);

			dao.insertCardRecord(cardRecord);

			// 发送通知
			List<User> userss = dao.getUserByStudent(student_name,studio,campus);
			for(int i = 0;i < userss.size(); i++){
				User user = userss.get(i);
				String openid_get = user.getOpenid();

				// 小程序
				sendSignUpRemind(openid_get,student_name,date_time,"0",subject,"卡签",card_id);

			}
			sendSignUpRemind(openid,student_name,date_time,"0",subject,"卡签",card_id);

		} catch (Exception e) {
//			throw new RuntimeException(e);
		}

		return 1;

	}

	@RequestMapping("/updateContract")
	@ResponseBody
	public int updateContract(String content, String openid,String type){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳
		List<User> users = dao.getUser(openid);
		String studio = users.get(0).getStudio();
		String campus = users.get(0).getCampus();

		try {
			List<Contract> contracts = dao.getContract(studio,campus);
			if(contracts.size()>0){
				if("text".equals(type)){
					dao.updateContractText(studio,campus,content);
				}else if("image".equals(type)){
					dao.updateContractUuid(studio,campus,content);
				}else if ("switch".equals(type)) {
					dao.updateContractType(studio,campus,content);
				}
			}else {
				Contract contract = new Contract();
				if("text".equals(type)){
					contract.setContract(content);
				}else if("image".equals(type)){
					contract.setUuid(content);
				}
				contract.setStudio(studio);
				contract.setCampus(campus);
				contract.setCreate_time(create_time);
				dao.insertContract(contract);
			}

		} catch (Exception e) {
//			throw new RuntimeException(e);
		}

		return 1;

	}

	@RequestMapping("/updateUserContract")
	@ResponseBody
	public int updateUserContract(String openid){
		try {
			dao.updateUserContract(openid,1);
		} catch (Exception e) {
//			throw new RuntimeException(e);
		}

		return 1;

	}


	@RequestMapping("/signUpSchedule")
	@ResponseBody
	public int signUpSchedule(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String update_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		String student_name = request.getParameter("student_name");
		String studio = request.getParameter("studio");
		String date_time = request.getParameter("date_time");
		String mark = request.getParameter("mark");
		String class_count = request.getParameter("class_count");
		String duration = request.getParameter("duration");
		String class_number = request.getParameter("class_number");
		String subject = request.getParameter("subject");
		String openid = request.getParameter("openid");
		String to_send = request.getParameter("to_send");
		if(to_send == null || to_send.isEmpty() || "undefined".equals(to_send)){
			to_send = "1";
		}
		String class_id = request.getParameter("class_id");
		if(class_id == null || class_id.isEmpty() || "undefined".equals(class_id)){
			class_id = "0";
		}

		// 获取用户信息
		List<User> list_user = dao.getUser(openid);
		String campus = list_user.get(0).getCampus();
		String nick_name = list_user.get(0).getNick_name();
		String package_id = request.getParameter("package_id");
		if(package_id == null || package_id.isEmpty() || "undefined".equals(package_id)){
			package_id = "0";
		}
		// 添加课包id
		if ("0".equals(package_id)) {
			List<LessonPackage> lessonPackages_mark = dao.getLessonPackageByMark(student_name,studio,campus,subject,class_number);
			List<LessonPackage> lessonPackages = dao.getLessonPackage(student_name,studio,campus,subject);
			List<Lesson> lessons = dao.getLessonByNameSubject(student_name,studio,subject,campus);

			if(lessonPackages_mark.size()>0){
				for (int i = 0; i < lessonPackages_mark.size(); i++) {
					LessonPackage lessonPackage  = lessonPackages_mark.get(i);
					String package_id_get = lessonPackage.getId();
					String mark_get = lessonPackage.getMark();
					Float all_lesson = lessonPackage.getAll_lesson();
					Float give_lesson = lessonPackage.getGive_lesson();
					List<SignUp> signUps = dao.getSignUpByPackageId(studio,campus,package_id_get);
					Float package_sum = 0.0f;
					if(signUps.size()>0){
						for (int j = 0; j < signUps.size(); j++) {
							Float count = signUps.get(j).getCount();
							package_sum = package_sum + count;
						}
					}
					Float lesson_left = all_lesson + give_lesson - package_sum;
					if(lesson_left > 0){
						package_id = package_id_get;
						break;
					}
				}
			}

			if(lessonPackages.size()>0 && "0".equals(package_id)){
				for (int i = 0; i < lessonPackages.size(); i++) {
					LessonPackage lessonPackage  = lessonPackages.get(i);
					String package_id_get = lessonPackage.getId();
					Float all_lesson = lessonPackage.getAll_lesson();
					Float give_lesson = lessonPackage.getGive_lesson();
					List<SignUp> signUps = dao.getSignUpByPackageId(studio,campus,package_id_get);
					Float package_sum = 0.0f;
					if(signUps.size()>0){
						for (int j = 0; j < signUps.size(); j++) {
							Float count = signUps.get(j).getCount();
							package_sum = package_sum + count;
						}
					}
					Float lesson_left = all_lesson + give_lesson - package_sum;
					if(lesson_left > 0){
						package_id = package_id_get;
						break;
					}
				}
			}

			if(lessons.size()>0 && "0".equals(package_id)) {
				Lesson lesson = lessons.get(0);
				String lesson_id = lesson.getId();
				String related_id = lesson.getRelated_id();
				String[] related_id_list = related_id.split(",");
				for (int i = 0; i < related_id_list.length; i++) {
					String id_get = related_id_list[i];
					if (id_get != null && id_get != "" && !lesson_id.equals(id_get) && id_get != "no_id") {
						List<Lesson> lessons_get = dao.getLessonById(id_get);
						if (lessons_get.size() > 0) {
							Lesson lesson_get = lessons_get.get(0);
							String student_name_get = lesson_get.getStudent_name();
							String subject_get = lesson_get.getSubject();
							List<LessonPackage> lessonPackages_get = dao.getLessonPackage(student_name_get, studio, campus, subject_get);
							if (lessonPackages_get.size() > 0) {
								for (int j = 0; j < lessonPackages_get.size(); j++) {
									LessonPackage lessonPackage  = lessonPackages_get.get(j);
									String package_id_get = lessonPackage.getId();
									Float all_lesson = lessonPackage.getAll_lesson();
									Float give_lesson = lessonPackage.getGive_lesson();
									List<SignUp> signUps = dao.getSignUpByPackageId(studio,campus,package_id_get);
									Float package_sum = 0.0f;
									if(signUps.size()>0){
										for (int k = 0; k < signUps.size(); k++) {
											Float count = signUps.get(k).getCount();
											package_sum = package_sum + count;
										}
									}
									Float lesson_left = all_lesson + give_lesson - package_sum;
									if(lesson_left > 0){
										package_id = package_id_get;
										break;
									}
								}
							}
						}
					}
				}
			}
		}

		try {
			Schedule schedule =new Schedule();
			SignUp signUp = new SignUp();
			schedule.setStudent_name(student_name);
			schedule.setStudio(studio);
			schedule.setUpdate_time(update_time);
			loginService.updateSchedule(schedule);

			List<Lesson> lessons = dao.getLessonByNameSubject(student_name, studio,subject,campus);
			Float count = 0.0f;
			Integer coins = 0;
			Float left_amount = 0.0f;
			String related_id = "no_id";
			if(lessons.size()>0){
				count = lessons.get(0).getMinus();
				Float coins_get = lessons.get(0).getCoins();
				coins = Math.round(coins_get);
				left_amount = lessons.get(0).getLeft_amount() - count;
				related_id = lessons.get(0).getRelated_id();
			}

			if(Float.parseFloat(class_count) != 100){
				count = Float.parseFloat(class_count);
			}

			// 签到记录
			signUp.setStudent_name(student_name);
			signUp.setStudio(studio);
			signUp.setSign_time(update_time);
			signUp.setCreate_time(date_time + " 00:00:00");
			signUp.setMark(mark);
			signUp.setDuration(duration);
			signUp.setCount(count);
			signUp.setSubject(subject);
			signUp.setTeacher(nick_name);
			signUp.setCampus(campus);
			if(package_id == null || package_id.isEmpty() || "undefined".equals(package_id)){
				package_id = "0";
			}
			signUp.setPackage_id(package_id);
			if(class_number == null || class_number.isEmpty() || "undefined".equals(class_number)){
				class_number = "无班号";
			}
			signUp.setClass_number(class_number);
			signUp.setClass_id(class_id);

			int insert_res = loginService.insertSignUp(signUp);

			// 扣课时
			if(insert_res>0){
				if("no_id".equals(related_id)){
					loginService.updateMinusLesson(student_name,studio,count,subject,campus);
				}else{
					loginService.syncUpdateMinusLesson(student_name,studio,count,subject,campus);
				}
				loginService.updateAddPoints(student_name,studio,coins,subject,campus,"上课积分","上课积分");

				// 发送通知
				if("1".equals(to_send)){
					List<User> users = dao.getUserByStudent(student_name,studio,campus);
					for(int i = 0;i < users.size(); i++){
						User user = users.get(i);
						String subscription = user.getSubscription();
						String openid_get = user.getOpenid();

						// pwa
						if(subscription != null){
							JSONObject payload = new JSONObject();
							payload.put("title","签到成功");
							payload.put("message","学生名:" + student_name+"\n上课日期:"+ date_time + "\n本次扣课:" + count + "\n剩余课时:" + left_amount );
							String status = webPushService.sendNotification(subscription,Constants.publickey,Constants.privatekey,payload.toString());
							System.out.printf("status:" + status);
						}

						// 小程序
						sendSignUpRemind(openid_get,student_name,date_time,class_count,subject,class_number,"no_id");

					}
					sendSignUpRemind(openid,student_name,date_time,class_count,subject,class_number,"no_id");
				}
			}


		} catch (Exception e) {
			e.printStackTrace();
		}

		return 1;

	}

	@RequestMapping("/leaveRecord")
	@ResponseBody
	public int leaveRecord(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		String mark_leave = request.getParameter("mark_leave");
		if(mark_leave == null || mark_leave.isEmpty() || "undefined".equals(mark_leave)){
			mark_leave = "家长请假";
		}
		String class_number = request.getParameter("class_number");
		String studio = request.getParameter("studio");
		String student_name = request.getParameter("student_name");
		String date_time = request.getParameter("date_time");
		String duration = request.getParameter("duration");
		String subject = request.getParameter("subject");
		String openid = request.getParameter("openid");


		try {
			SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
			Date date = sdf.parse(date_time);
			Calendar calendar = Calendar.getInstance();
			calendar.setTime(date);
			Integer weekDayChoose = 0;
			int weekDay = calendar.get(Calendar.DAY_OF_WEEK);
			if(weekDay == 1){
				weekDayChoose = 7;
			}else {
				weekDayChoose = weekDay -1;
			}
			String chooseLesson = "星期"+  weekDayChoose + "," + subject + "," + class_number + "," + duration ;
			List<User> users = dao.getUserByChooseLesson(chooseLesson,studio);
			StringBuffer official_openid = new StringBuffer();
			for(int i=0;i < users.size();i++){
				String official_openid_get = users.get(i).getOfficial_openid();
				official_openid.append(official_openid_get);
				official_openid.append(",");
			}
			if(official_openid.length()>0) {
				official_openid = official_openid.deleteCharAt(official_openid.lastIndexOf(","));
			}

			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			String teacher = list_user.get(0).getNick_name();


			Leave leave =new Leave();
			leave.setStudent_name(student_name);
			leave.setStudio(studio);
			leave.setDate_time(date_time);
			leave.setDuration(duration);
			leave.setCreate_time(create_time);
			String mark = mark_leave;
			leave.setMark_leave(mark);
			leave.setSubject(subject);
			leave.setMakeup_date("无");
			leave.setCampus(campus);
			leave.setLeave_type("请假");

			List<Leave> leaves = dao.getLeaveByDateDuration(student_name,studio,date_time,duration,subject);
			if(leaves.size() == 0){
				int result = dao.insertLeave(leave);
				// 发请假通知
				if(result>0){
					loginService.leaveRemind(official_openid.toString(),student_name,studio,campus,subject,duration,date_time,mark);
				}
			}

		} catch (Exception e) {
			e.printStackTrace();
		}

		return 1;

	}

	@RequestMapping("/singleAdd")
	@ResponseBody
	public int singleAdd(HttpServletRequest request, HttpServletResponse response){
		Calendar cal = Calendar.getInstance();
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳
		try {
			cal.setTime(df.parse(create_time));
		} catch (ParseException e) {
			e.printStackTrace();
		}

		String subject = request.getParameter("subject");
		String studio = request.getParameter("studio");
		String student_name = request.getParameter("student_name");
		String total_amount = request.getParameter("total_amount");
		if(total_amount == null || total_amount.isEmpty() || "undefined".equals(total_amount)){
			total_amount = "0";
		}
		String left_amount = request.getParameter("left_amount");
		if(left_amount == null || left_amount.isEmpty() || "undefined".equals(left_amount)){
			left_amount = "0";
		}
		String give_lesson = request.getParameter("give_lesson");
		if(give_lesson == null || give_lesson.isEmpty() || "undefined".equals(give_lesson)){
			give_lesson = "0";
		}
		String openid = request.getParameter("openid");
		List<User> list_user = dao.getUser(openid);
		String campus = list_user.get(0).getCampus();
		String nick_name= list_user.get(0).getNick_name();

        Integer point_status = 0;
        List<Lesson> lessons_init = dao.getLesson(studio,campus);
        if(lessons_init.size()>0){
            point_status = lessons_init.get(0).getPoint_status();
        }

		try {
			Lesson lesson =new Lesson();
			lesson.setSubject(subject);
			lesson.setStudio(studio);
			lesson.setStudent_name(student_name);
			lesson.setTotal_amount(Float.parseFloat(total_amount) + Float.parseFloat(give_lesson));
			lesson.setLeft_amount(Float.parseFloat(left_amount) + Float.parseFloat(give_lesson));
			lesson.setCreate_time(create_time);
			lesson.setCoins(1.00f);
			lesson.setPoints(0);
			lesson.setPrice(0.00f);
			lesson.setMinus(1.00f);
			lesson.setCampus(campus);
            lesson.setPoint_status(point_status);
			dao.insertLesson(lesson);

			LessonPackage lessonPackage = new LessonPackage();
			lessonPackage.setStudent_name(student_name);
			lessonPackage.setStart_date(create_time);
			lessonPackage.setEnd_date(create_time);
			lessonPackage.setCampus(campus);
			lessonPackage.setStudio(studio);
			lessonPackage.setSubject(subject);
			lessonPackage.setCreate_time(create_time);
			lessonPackage.setAll_lesson(Float.parseFloat(total_amount));
			lessonPackage.setTotal_money(0.0f);
			lessonPackage.setDiscount_money(0.0f);
			lessonPackage.setMark("初次录入");
			lessonPackage.setGive_lesson(Float.parseFloat(give_lesson));
			lessonPackage.setNick_name(nick_name);
			dao.insertLessonPackage(lessonPackage);

			if(lesson.getTotal_amount() - lesson.getLeft_amount() > 0.0f){
				SignUp signUp = new SignUp();
				signUp.setStudio(studio);
				signUp.setSign_time(create_time);
				signUp.setMark("录前消课");
				signUp.setCount(0.0f);
				signUp.setTeacher(nick_name);
				signUp.setCreate_time(create_time);
				signUp.setDuration("00:00:00");
				signUp.setClass_number("无班号");
				signUp.setCampus(campus);
				signUp.setStudent_name(student_name);
				signUp.setSubject(subject);
				signUp.setPackage_id("0");
				List<LessonPackage> packages = dao.getLessonPackage(student_name,studio,campus,subject);
				if(packages.size() > 0){
					String package_id_get = packages.get(0).getId();
					signUp.setPackage_id(package_id_get);
				}
				signUp.setClass_id("0");
				List<SignUp> signUps_list = dao.getSignUpByBacth(student_name,studio,subject,campus);
				if(signUps_list.size()==0){
					signUp.setCount(lesson.getTotal_amount() - lesson.getLeft_amount());
					loginService.insertSignUp(signUp);
				}
			}
		} catch (Exception e) {
			e.printStackTrace();
		}

		return 1;

	}

	@RequestMapping("/updateComment")
	@ResponseBody
	public int updateComment(HttpServletRequest request, HttpServletResponse response){

		//获取文字
		String content = request.getParameter("content");
		//获取课堂目标
		String type = request.getParameter("type");
		//获取id
		String id = request.getParameter("id");

		try {
			List<Message> messages_get = dao.getDetails(Integer.parseInt(id));
			Message message = messages_get.get(0);

			if("target".equals(type)){
				message.setClass_target(content);
			}else if("comment".equals(type)){
				message.setComment(content);
			}else if("create_time".equals(type)){
				message.setCreate_time(content);
			}else if("video".equals(type)){
				message.setVuuid(content);
			}else if("class_name".equals(type)){
				message.setClass_name(content);
			}else if("duration".equals(type)){
				message.setDuration(content);
			}else if("student_name".equals(type)){
				message.setStudent_name(content);
			}else if("subject".equals(type)){
				message.setSubject(content);
			}else if("type".equals(type)){
				message.setType(content);
			}

			dao.updateComment(message);
		} catch (Exception e) {
			e.printStackTrace();
		}

		return 1;

	}

	@RequestMapping("/updateFinal")
	@ResponseBody
	public int updateFinal(HttpServletRequest request, HttpServletResponse response){

		//获取文字
		String studio = request.getParameter("studio");

		String openid = request.getParameter("openid");
		List<User> list_user = dao.getUser(openid);
		String campus = list_user.get(0).getCampus();

		String final_time = request.getParameter("final_time");

		String type = request.getParameter("type");

		try {
			if("final_time".equals(type)){
				dao.updateFinalTime(studio,campus,final_time);
			}else if("leave_times".equals(type)){
				dao.updateLeaveTimes(studio,campus,final_time);
			}

		} catch (Exception e) {
			e.printStackTrace();
		}

		return 1;

	}

	@RequestMapping("/updateUserDetail")
	@ResponseBody
	public int updateUserDetail(HttpServletRequest request, HttpServletResponse response){

		String openid = request.getParameter("openid");
		String type = request.getParameter("type");
		String content = request.getParameter("content");
		String id = request.getParameter("id");

		try {
			List<User> users = dao.getUserByOpenid(openid);
			User user = users.get(0);

			if("昵称".equals(type)){
				user.setNick_name(content);
				dao.updateUserByOpenid(user);
			}else if("电话".equals(type)) {
				user.setPhone_number(content);
				dao.updateUserByOpenid(user);
			}else if("地址".equals(type)) {
				user.setLocation(content);
				dao.updateUserByOpenid(user);
			}else if("更新学生".equals(type)){
				dao.updateUserStudentById(content,id);
			}else if("学生".equals(type)) {
				String studio =user.getStudio();
				List<User> users1 = dao.getUserByStudentOpenid("no_name",studio,openid);
				if(users1.size()>0){
					dao.updateUserStudentName(openid,content);
				}else {
					List<User> users2 = dao.getUserByStudentOpenid(content,studio,openid);
					if(users2.size()==0){
						user.setStudent_name(content);
						int update_res = dao.updateUserDelete(user);
						if(update_res==0 && openid.length() == 28 && studio.length() > 0){
							dao.insertUser(user);
						}
					}
				}
			}else if("注册卡".equals(type)){
				String[] content_list = content.split("_");
				String student_name = content_list[0];
				String phone_number = content_list[1];
				dao.updateUserStudentById(student_name,id);
				user.setPhone_number(phone_number);
				dao.updateUserByOpenid(user);
			}else if("校区".equals(type)){
				user.setOpenid(openid);
				user.setCampus(content);
				dao.updateUserByOpenid(user);
			}else if("工作室".equals(type)){
				user.setOpenid(openid);
				user.setStudio(content);
				user.setCampus(content);
				dao.updateUserByOpenid(user);
			} else if("is_studentmg".equals(type)){
				Integer is_studentmg_get = user.getIs_studentmg();
				Integer is_student = 1;
				if(is_studentmg_get == 1){
					is_student = 0;
				}
				user.setIs_studentmg(is_student);
				dao.updateUserByOpenid(user);
			}else if("is_arrange".equals(type)){
				Integer is_arrange_get = user.getIs_arrange();
				Integer is_arrange = 1;
				if(is_arrange_get == 1){
					is_arrange = 0;
				}
				user.setIs_arrange(is_arrange);
				dao.updateUserByOpenid(user);
			}else if("is_recommend".equals(type)){
				Integer is_recommend_get = user.getIs_recommend();
				Integer is_recommend = 1;
				if(is_recommend_get == 1){
					is_recommend = 0;
				}
				user.setIs_recommend(is_recommend);
				dao.updateUserByOpenid(user);
			}

		} catch (Exception e) {
			e.printStackTrace();
		}
		return 1;
	}

	@RequestMapping("/updateAlbumById")
	@ResponseBody
	public int updateAlbumById(HttpServletRequest request, HttpServletResponse response){

		String type = request.getParameter("type");
		String content = request.getParameter("content");
		String id = request.getParameter("id");

		try {
			List<Album> albums = dao.getAlbumById(id);
			Album album = albums.get(0);

			if("名称".equals(type)){
				album.setName(content);
			}else if("简介".equals(type)) {
				album.setIntro(content);
			}else if("价格".equals(type)) {
				album.setPrice(Float.parseFloat(content));
			}
			dao.updateAlbumById(album);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return 1;
	}

	@RequestMapping("/updateCombine")
	@ResponseBody
	public int updateCombine(HttpServletRequest request, HttpServletResponse response){

		String studio = request.getParameter("studio");
		String student_name = request.getParameter("student_name");
		String openid = request.getParameter("openid");
		List<User> list_user = dao.getUser(openid);
		String campus = list_user.get(0).getCampus();
		String is_combine = request.getParameter("is_combine");
		Integer combine = 0;
		if("分".equals(is_combine)){
			combine = 1;
		}

		Lesson lesson = new Lesson();
		lesson.setIs_combine(combine);
		lesson.setStudio(studio);
		lesson.setCampus(campus);
		lesson.setStudent_name(student_name);


		try {
			dao.updateCombine(lesson);
		} catch (Exception e) {
			e.printStackTrace();
		}

		return 1;

	}

	@RequestMapping("/updateMinusByType")
	@ResponseBody
	public int updateMinusByType(HttpServletRequest request, HttpServletResponse response) {
		String studio = request.getParameter("studio");
		String class_number = request.getParameter("class_number");
		String duration = request.getParameter("duration");
		String subject = request.getParameter("subject");
		String minus = request.getParameter("minus");
		String minus_type = request.getParameter("minus_type");
		String minus_student = request.getParameter("minus_student");
		String openid = request.getParameter("openid");
		List<User> list_user = dao.getUser(openid);
		String campus = list_user.get(0).getCampus();

		if (minus_type.equals("single")) {
			dao.updateLessonMinus(Float.parseFloat(minus), studio, minus_student, campus, subject);
		} else if (minus_type.equals("class")) {
			String[] student_list = minus_student.split(",");
			for (int i = 0; i < student_list.length; i++) {
				String student_name = student_list[i];
				dao.updateLessonMinus(Float.parseFloat(minus), studio, student_name, campus, subject);
			}
		}
		return 1;
	}

	@RequestMapping("/updateWebsite")
	@ResponseBody
	public int updateWebsite(HttpServletRequest request, HttpServletResponse response) {
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		String content = request.getParameter("content");
		String type = request.getParameter("type");
		String openid = request.getParameter("openid");
		List<User> users = dao.getUser(openid);
		User user = users.get(0);
		String campus = user.getCampus();
		String studio = user.getStudio();

		List<Website> websites = dao.getWebsite(studio,campus);
		if(websites.size() == 0){
			Website website = new Website();
			website.setStudio(studio);
			website.setCampus(campus);
			website.setCreate_time(create_time);
			dao.insertWebsite(website);
			websites = dao.getWebsite(studio,campus);
		}
		Website website = websites.get(0);
		String id = website.getId();
		if("company".equals(type)){
			dao.updateWebsiteCompany(id,content);
		} else if ("teacher".equals(type)) {
			dao.updateWebsiteTeacher(id,content);
		} else if ("uuids".equals(type)) {
			dao.updateWebsiteUuids(id,content);
		}


		return 1;
	}

	@RequestMapping("/updateCard")
	@ResponseBody
	public int updateCard(HttpServletRequest request, HttpServletResponse response) {
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		String content = request.getParameter("content");
		String type = request.getParameter("type");
		String id = request.getParameter("id");

		if("卡图".equals(type)){
			dao.updateCardUuid(id,content);
		}else if("卡类".equals(type)){
			dao.updateCardType(id,content);
		}else if("备注".equals(type)){
			dao.updateCardMark(id,content);
		}else if("开始时间".equals(type)){
			dao.updateCardStartDate(id,content);
		}else if("结束时间".equals(type)){
			dao.updateCardEndDate(id,content);
		}else if("价格".equals(type)){
			dao.updateCardPrice(id,content);
		}

		return 1;
	}

	@RequestMapping("/updateCardRecordTeacher")
	@ResponseBody
	public int updateCardRecordTeacher(HttpServletRequest request, HttpServletResponse response) {
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		String id = request.getParameter("id");
		String teacher = request.getParameter("teacher");
		dao.updateCardRecordTeacher(id,teacher);

		return 1;
	}

	@RequestMapping("/updateGiftDetail")
	@ResponseBody
	public int updateGiftDetail(HttpServletRequest request, HttpServletResponse response) {
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		String content = request.getParameter("content");
		String type = request.getParameter("type");
		String id = request.getParameter("id");

		List<GiftList> giftLists = dao.getGiftListById(id);
		GiftList giftList = giftLists.get(0);

		if("名称".equals(type)){
			giftList.setGift_name(content);
		}else if("备注".equals(type)){
			giftList.setMark(content);
		}else if("价格".equals(type)){
			giftList.setPrice(Float.parseFloat(content));
		}else if("库存".equals(type)){
			giftList.setAmount(Integer.parseInt(content));
		}else if("积分".equals(type)){
			giftList.setCoins(Integer.parseInt(content));
		}else if("时间".equals(type)){
			giftList.setCreate_time(create_time);
		}
		dao.updateGiftDetail(giftList);

		return 1;
	}

	@RequestMapping("/updateDetailPhoto")
	@ResponseBody
	public int updateDetailPhoto(HttpServletRequest request, HttpServletResponse response){

		//获取文字
		String class_target = request.getParameter("class_target");

		String studio = request.getParameter("studio");

		String id = request.getParameter("id");
		if(id == null || id.isEmpty() || "undefined".equals(id)){
			id = "0";
		}

		String uuids = request.getParameter("uuids");
		if(uuids == null || uuids.isEmpty() || "undefined".equals(uuids)){
			uuids = "noid";
		}

		String vuuid = request.getParameter("vuuid");
		if(vuuid == null || vuuid.isEmpty() || "undefined".equals(vuuid)){
			vuuid = "noid";
		}

		List<String> list_new = new ArrayList<>();
		String[] uuids_get_list = null;
		String[] uuids_c_get_list = null;
		String[] uuids_add_list = null;

		String uuids_get =null;
		String uuids_c_get =null;
		String uuids_add =null;
		try {
			List<Message> list = dao.getUuidById(Integer.parseInt(id));
			Message message = list.get(0);
			if(list.size()>0){
				uuids_get = message.getUuids();
				uuids_c_get = message.getUuids_c();
				String vuuid_get = message.getVuuid();
				if(!"noid".equals(vuuid)){
					vuuid_get = vuuid;
				}


				// 优先处理新图
				if(uuids.length()>0){
					uuids_add = uuids.replace("\"","").replace("[","").replace("]","");
					if(uuids_add.length()>0){
						uuids_add_list = uuids_add.split(",");
						for(int i =0;i<uuids_add_list.length;i++){
							list_new.add(uuids_add_list[i]);
						}
					}
				}

				// 处理课评
				if("课评".equals(class_target)){
					if(uuids_get.length()>0){
						uuids_get = uuids_get.replace("\"","").replace("[","").replace("]","");
						uuids_get_list = uuids_get.split(",");
						for(int i =0;i<uuids_get_list.length;i++){
							list_new.add(uuids_get_list[i]);
						}
					}
					dao.updateUuids(Integer.parseInt(id),studio,list_new.toString().replace(" ",""),vuuid_get);
				}

				// 处理课评
				if("课后作业".equals(class_target)){
					if(uuids_c_get != null){
						uuids_c_get = uuids_c_get.replace("\"","").replace("[","").replace("]","");
						uuids_c_get_list = uuids_c_get.split(",");
						for(int i =0;i<uuids_c_get_list.length;i++){
							list_new.add(uuids_c_get_list[i]);
						}
					}
					dao.updateUuids_c(Integer.parseInt(id),studio,list_new.toString().replace(" ",""),vuuid_get);
				}

			}
		} catch (Exception e) {
			e.printStackTrace();
		}

		return 1;

	}

	@RequestMapping("/updatePptMenu")
	@ResponseBody
	public int updatePptMenu(HttpServletRequest request, HttpServletResponse response){

		//获取参数
		String type = request.getParameter("type");
		String content = request.getParameter("content");
		String id = request.getParameter("id");

		try {
			List<PptMenu> pptMenus = dao.getPptMenuById(id);
			PptMenu pptMenu = pptMenus.get(0);
			if("名称".equals(type)){
				pptMenu.setPpt_name(content);
				dao.updatePptMenuById(pptMenu);
			} else if ("类别".equals(type)) {
				pptMenu.setCategory(content);
				dao.updatePptMenuById(pptMenu);
			}else if ("简介".equals(type)) {
				pptMenu.setIntroduce(content);
				dao.updatePptMenuById(pptMenu);
			}else if ("图片".equals(type)) {
				pptMenu.setUuids(content);
				dao.updatePptMenuById(pptMenu);
			}else if ("size_limit".equals(type)) {
				pptMenu.setSize_limit(Float.parseFloat(content));
				dao.updatePptMenuSizeByStudioType(pptMenu);
			}else if ("uuid".equals(type)) {
				pptMenu.setUuid(content);
				dao.updatePptMenuById(pptMenu);
			}

		} catch (Exception e) {
			throw new RuntimeException(e);
		}

		return 1;

	}

	@RequestMapping("/updateBackUrl")
	@ResponseBody
	public int updateBackUrl(HttpServletRequest request, HttpServletResponse response){

		//获取文字
		String class_target = request.getParameter("class_target");
		String studio = request.getParameter("studio");
		String openid = request.getParameter("openid");
		String uuids = request.getParameter("uuids");

		User user = new User();
		user.setBack_uuid(uuids);
		user.setOpenid(openid);

		try {
			dao.updateUserBackUrl(user);
		} catch (Exception e) {
			throw new RuntimeException(e);
		}

		return 1;

	}

	@RequestMapping("/updateCommunicateNewTeacher")
	@ResponseBody
	public int updateCommunicateNewTeacher(HttpServletRequest request, HttpServletResponse response){
		String id = request.getParameter("id");
		String new_teacher = request.getParameter("new_teacher");
		String counts = request.getParameter("counts");

		try {
			List<CommunicateRecord> communicateRecords = dao.getCommunicateById(id);
			CommunicateRecord communicateRecord = communicateRecords.get(0);
			String studio = communicateRecord.getStudio();
			String campus = communicateRecord.getCampus();
			String teacher = communicateRecord.getTeacher();

			dao.updateCommunicateNewTeacher(new_teacher,studio,campus,teacher,Integer.parseInt(counts));
		} catch (NumberFormatException e) {
			throw new RuntimeException(e);
		}

		return 1;
	}

	@RequestMapping("/updateCommunicate")
	@ResponseBody
	public int updateCommunicate(HttpServletRequest request, HttpServletResponse response){

		//获取文字
		String type = request.getParameter("type");
		String id = request.getParameter("id");
		String content = request.getParameter("content");
		String uuids = request.getParameter("uuids").replace("\"","").replace("[","").replace("]","");

		try {
			List<CommunicateRecord> communicateRecords = dao.getCommunicateById(id);
			CommunicateRecord communicateRecord = communicateRecords.get(0);
			if("记录".equals(type)){
				communicateRecord.setContent(content);
				dao.updateCommunicateDetail(communicateRecord);
			}else if("新增图片".equals(type)){
				String uuids_get = communicateRecord.getUuids();
				if(uuids_get != null){
					if(uuids_get.length() > 5){
						uuids = uuids_get + "," + uuids;
						communicateRecord.setUuids(uuids);
					}else{
						communicateRecord.setUuids(uuids);
					}
				}else{
					communicateRecord.setUuids(uuids);
				}
				dao.updateCommunicateDetail(communicateRecord);
			}else if("删除图片".equals(type)){
				String uuids_get = communicateRecord.getUuids();
				if(uuids_get != null){
					String[] result = uuids_get.split(",");
					List<String> list_new = new ArrayList<>();
					for(int i =0;i<result.length;i++){
						if(!result[i].equals(uuids)){
							list_new.add(result[i]);
						}
					}
					communicateRecord.setUuids(list_new.toString().replace(" ","").replace("[","").replace("]",""));
					dao.updateCommunicateDetail(communicateRecord);
				}
			}else if("电话".equals(type)){
				communicateRecord.setPhone_number(content);
				dao.updateCommunicateDetail(communicateRecord);
			}else if("状态".equals(type)){
				Integer status = communicateRecord.getStatus();
				int status_new = 1;
				if(status == 1){
					status_new = 0;
				}
				communicateRecord.setStatus(status_new);
				dao.updateCommunicateDetail(communicateRecord);
			}else if("类型".equals(type)){
				String student_name = communicateRecord.getStudent_name();
				dao.updateCommunicateType(student_name,content);
			}else if("学生名".equals(type)){
				communicateRecord.setStudent_name(content);
				dao.updateCommunicateDetail(communicateRecord);
			}else if("科目".equals(type)){
				communicateRecord.setSubject(content);
				dao.updateCommunicateDetail(communicateRecord);
			}else if("电话".equals(type)){
				communicateRecord.setPhone_number(content);
				dao.updateCommunicateDetail(communicateRecord);
			}else if("年龄".equals(type)){
				communicateRecord.setAge(content);
				dao.updateCommunicateDetail(communicateRecord);
			}else if("出生日期".equals(type)){
				communicateRecord.setBirthday(content);
				dao.updateCommunicateDetail(communicateRecord);
			}else if("备注".equals(type)){
				communicateRecord.setMark(content);
				dao.updateCommunicateDetail(communicateRecord);
			}else if("负责人".equals(type)){
				communicateRecord.setTeacher(content);
				dao.updateCommunicateDetail(communicateRecord);
			}

		} catch (Exception e) {
			throw new RuntimeException(e);
		}
		return 1;

	}

	@RequestMapping("/updateAvatar")
	@ResponseBody
	public int updateAvatar(HttpServletRequest request, HttpServletResponse response){

		//获取文字
		String avatarurl = request.getParameter("avatarurl");

		String openid = request.getParameter("openid");

		try {
			User user =new User();
			user.setAvatarurl(avatarurl);
			user.setOpenid(openid);
			dao.updateAvatar(user);

		} catch (Exception e) {
			e.printStackTrace();
		}

		return 1;

	}

	@RequestMapping("/updateLessonAvatar")
	@ResponseBody
	public int updateLessonAvatar(HttpServletRequest request, HttpServletResponse response){

		try {
			String id = request.getParameter("id");
			String uuid = request.getParameter("uuid");
			dao.updateLessonAvatar(id,uuid);
		} catch (Exception e) {
			e.printStackTrace();
		}

		return 1;

	}

	@RequestMapping("/modifyLesson")
	@ResponseBody
	public int modifyLesson(HttpServletRequest request, HttpServletResponse response){

		//获取文字
		String id = request.getParameter("id");

		String content = request.getParameter("content");

		String modifyHead = request.getParameter("modifyHead");

		List<Lesson> lessons = dao.getLessonById(id);
		Lesson lesson = lessons.get(0);
		String studio = lesson.getStudio();
		String student_name = lesson.getStudent_name();
		String campus = lesson.getCampus();
		String subject = lesson.getSubject();
		Integer is_combine = lesson.getIs_combine();
		String related_id = lesson.getRelated_id();

		try {
			if("阶段".equals(modifyHead)){
				dao.updateLessonAgeById(id,content);
			}else if("科目".equals(modifyHead)){
				dao.updateLessonSubjectById(id,content);
				dao.updateSignUpSubject(studio,student_name,campus,subject,content);
				dao.updateLessonPackageSubject(student_name,studio,subject,campus,content);
			}else if("校区".equals(modifyHead)){
				dao.updateLessonCampusById(id,content);
				dao.updateSignUpCampus(studio,student_name,subject,campus,content);
				dao.updateLessonPackageCampus(student_name,studio,subject,campus,content);
			}else if("学生名".equals(modifyHead)){
				dao.updateLessonStudentNameById(id,content);
				dao.updateScheduleName(content,student_name,studio,campus,subject);
				dao.updateSignUpRecordName(content,student_name,studio,campus,subject);
				dao.updateLessonPackageName(content,student_name,studio,campus,subject);
				dao.updateCommentName(content,student_name,studio,campus,subject);
				dao.updateGiftRecordName(content,student_name,studio,campus,subject);
			}else if("电话".equals(modifyHead)){
				dao.updateLessonPhoneNumberById(id,content);
			}else if("催缴".equals(modifyHead)){
				Integer urge_payment = lesson.getUrge_payment();
				Integer status = 1;
				if(urge_payment == 1){
					status = 0;
				}
				dao.updateLessonUrgePaymentById(id,status);
			}else if("在读学校".equals(modifyHead)){
				dao.updateLessonSchoolById(id,content);
			}else if("家庭住址".equals(modifyHead)){
				dao.updateLessonLocationById(id,content);
			}else if("生日".equals(modifyHead)){
				dao.updateLessonBirthdateById(id,content);
			}else if("余课时".equals(modifyHead) || "总课时".equals(modifyHead)){
				if("余课时".equals(modifyHead)){
					lesson.setLeft_amount(Float.parseFloat(content));
				}else{
					lesson.setTotal_amount(Float.parseFloat(content));
				}
				if(is_combine == 0){
					dao.updateLesson(lesson);
				}else if (is_combine == 1){
					dao.updateLessonBoth(lesson);
				}
				try {
					if(!"no_id".equals(related_id)){
						String[] related_id_list = related_id.split(",");
						for(int j=0;j < related_id_list.length; j++){
							String id_get = related_id_list[j];
							List<Lesson> lessons1 = dao.getLessonById(id_get);
							if(lessons1.size()>0){
								Lesson lesson_get = lessons1.get(0);
								String student_name_get = lesson_get.getStudent_name();
								if(!student_name.equals(student_name_get)){
									lesson.setStudent_name(student_name_get);
									dao.updateLesson(lesson);
								}
							}
						}

					}
				} catch (NumberFormatException e) {
//					throw new RuntimeException(e);
				}
			}else if("单次扣课".equals(modifyHead)){
				dao.updateLessonMinus(Float.valueOf(content),studio,student_name,campus,subject);
			}else if("单课积分_单人".equals(modifyHead) || "单课积分_全部".equals(modifyHead)){
				if("单课积分_单人".equals(modifyHead)){
					dao.updateCoinsByStudent(Float.valueOf(content),studio,campus,student_name,subject);
				}else{
					dao.updateCoinsAll(Float.valueOf(content),studio,campus);
				}

			}else if("催缴余课".equals(modifyHead)){
				lesson.setUrge_number(Integer.parseInt(content));
				dao.updateLessonUrgeNumberByStudio(lesson);
			}else if("优先课包".equals(modifyHead)){
				Integer urge_first = lesson.getUrge_first();
				Integer status = 1;
				if(urge_first == 1){
					status = 0;
				}
				lesson.setUrge_first(status);
				dao.updateLessonUrgeNumberByStudio(lesson);
			}


		} catch (Exception e) {
			e.printStackTrace();
		}

		return 1;

	}


	@RequestMapping("/insertArrangement")
	@ResponseBody
	public int insertArrangement(HttpServletRequest request, HttpServletResponse response){

		try {
			String dayofweek = request.getParameter("dayofweek");
			String class_number = request.getParameter("class_number");
			String duration = request.getParameter("duration");
			String limits = request.getParameter("limits");
			String subject = request.getParameter("subject");
			String student_name = request.getParameter("student_name");
			String openid = request.getParameter("openid");
			String is_repeat = request.getParameter("is_repeat");
			String repeat_duration = request.getParameter("repeat_duration");
			String repeat_week = request.getParameter("repeat_week");

			SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd 00:00:00");//设置日期格式
			String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

			if (class_number == null || class_number.isEmpty() || "undefined".equals(class_number)){
				class_number = "无班号";
			}

			if (student_name == null || student_name.isEmpty() || "undefined".equals(student_name)){
				student_name = "无学生";
			}

			if (duration == null || duration.isEmpty() || "undefined".equals(duration)){
				duration = "00:00-00:00";
			}

			List<User> users = dao.getUser(openid);
			User user = users.get(0);
			String campus = user.getCampus();
			String studio = user.getStudio();
			int hours = user.getHours();

			List<Arrangement> arrangement_list = dao.getArrangementByDate(studio,dayofweek,class_number,duration,subject,campus);
			if(arrangement_list.size() == 0){
				Arrangement arrangement =new Arrangement();
				arrangement.setDayofweek(dayofweek);
				arrangement.setClass_number(class_number);
				arrangement.setDuration(duration);
				arrangement.setLimits(limits);
				arrangement.setStudio(studio);
				arrangement.setSubject(subject);
				arrangement.setCampus(campus);
				arrangement.setIs_repeat(Integer.parseInt(is_repeat));
				arrangement.setClass_type(Integer.parseInt(is_repeat));
				arrangement.setHours(hours);
				arrangement.setRemind(1);
				arrangement.setRepeat_duration(repeat_duration);
				arrangement.setRepeat_week(repeat_week);
				loginService.insertArrangement(arrangement);
				String chooseLesson = "星期"+  dayofweek + "," + subject + "," + class_number + "," + duration ;
				List<User> users_get = dao.getUserByChooseLesson(chooseLesson,studio);
				if(users_get.size() == 0){
					String lesson = user.getLessons();
					String new_lesson = lesson + "|" + chooseLesson;
					user.setLessons(new_lesson);
					loginService.updateBossLessons(user);
				}
			}

			if (!"无学生".equals(student_name)) {
				String add_date = null;
				if (dayofweek.equals("1")) {
					add_date = "2022-05-02";
				} else if (dayofweek.equals("2")) {
					add_date = "2022-05-03";
				} else if (dayofweek.equals("3")) {
					add_date = "2022-05-04";
				} else if (dayofweek.equals("4")) {
					add_date = "2022-05-05";
				} else if (dayofweek.equals("5")) {
					add_date = "2022-05-06";
				} else if (dayofweek.equals("6")) {
					add_date = "2022-05-07";
				} else if (dayofweek.equals("7")) {
					add_date = "2022-05-08";
				}

				Schedule schedule = new Schedule();
				List<String> list = Arrays.asList(student_name.split(","));
				for (int i = 0; i < list.size(); i++) {
					String list_student = list.get(i);
					schedule.setAdd_date(add_date);
					schedule.setAge("3-6");
					schedule.setStudent_name(list_student);
					schedule.setDuration(duration);
					schedule.setCreate_time(create_time);
					schedule.setUpdate_time(create_time);
					schedule.setStudio(studio);
					schedule.setClass_number(class_number);
					schedule.setStudent_type("ordinary");
					schedule.setStatus(1);
					schedule.setSubject(subject);
					schedule.setCampus(campus);
					schedule.setRemind(1);
					schedule.setHours(hours);
					schedule.setIs_try(0);
					List<Schedule> check_schedule = dao.getScheduleCheck(add_date,duration,class_number,subject,studio,campus,list_student);
					if(check_schedule.size()==0){
						loginService.insertSchedule(schedule);
					}
				}
			}

		} catch (Exception e) {
			e.printStackTrace();
		}

		return 1;

	}

	@RequestMapping("/insertOrder")
	@ResponseBody
	public int insertOrder(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		try {
			String nick_name =  request.getParameter("nick_name");
			String openid =  request.getParameter("openid");
			String phone_number =  request.getParameter("phone_number");
			String location =  request.getParameter("location");
			String group_role =  request.getParameter("group_role");
			String goods_id =  request.getParameter("goods_id");
			String sub_goods_id =  request.getParameter("sub_goods_id");
			if(sub_goods_id == null || sub_goods_id.isEmpty() || "undefined".equals(sub_goods_id)){
				sub_goods_id = "no_id";
			}

			String leader_id =  request.getParameter("leader_id");
			String type =  request.getParameter("type");

			String counts =  request.getParameter("counts");
			if(counts == null || counts.isEmpty() || "undefined".equals(counts)){
				counts = "1";
			}

			String amount =  request.getParameter("amount");
			if(amount == null || amount.isEmpty() || "undefined".equals(amount)){
				amount = "0";
			}

			String group_number =  request.getParameter("group_number");
			if(group_number == null || group_number.isEmpty() || "undefined".equals(group_number)){
				group_number = "0";
			}

			String order_no =  request.getParameter("order_no");

			String studio = null;
			String goods_name = null;
			int status = 0;
			if("跳蚤市场".equals(type)){
				List<Album> albums = dao.getAlbumById(goods_id);
				Album album = albums.get(0);
				studio = album.getStudio();
				goods_name = album.getName();
				status = 1;
			}else{
				List<GoodsList> goodslists = dao.getGoodsListById(goods_id);
				GoodsList goodsList = goodslists.get(0);
				studio = goodsList.getStudio();
				Integer pay_type = goodsList.getPay_type();
				goods_name = goodsList.getGoods_name();
				if(pay_type == 1){
					status =1;
				}
			}

			Order order = new Order();
			order.setNick_name(nick_name);
			order.setOpenid(openid);
			order.setPhone_number(phone_number);
			order.setLocation(location);
			order.setStudio(studio);
			order.setCreate_time(create_time);
			order.setGroup_role(group_role);
			order.setGoods_id(goods_id);
			order.setLeader_id(leader_id);
			order.setType(type);
			order.setAmount(Float.parseFloat(amount));
			order.setCounts(Integer.parseInt(counts));
			order.setSub_goods_id(sub_goods_id);
			order.setStatus(status);
			order.setGoods_name(goods_name);
			order.setOrder_no(order_no);
			order.setGroup_number(Integer.parseInt(group_number));

			loginService.insertOrder(order);

			// 新用户自动注册
			List<User> users = dao.getUserByOpenid(openid);
			if(users.size() == 0){
				List<User> bosses = dao.getBossByStudioOnly(studio);
				User user = bosses.get(0);
				user.setOpenid(openid);
				user.setStudio(studio);
				user.setCampus(studio);
				user.setCreate_time(create_time);
				user.setRole("client");
				user.setUser_type("新用户");
				user.setStudent_name("no_name");
				user.setNick_name("微信用户");
				user.setPhone_number(phone_number);

				dao.insertUser(user);
			}else{
				User user = users.get(0);
				user.setPhone_number(phone_number);
				dao.updateUserByOpenid(user);
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		return 1;
	}

	@RequestMapping("/insertPptMenu")
	@ResponseBody
	public int insertPptMenu(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		try {
			String openid =  request.getParameter("openid");
			List<User> users =dao.getUser(openid);
			User user = users.get(0);
			String studio = user.getStudio();
			String campus = user.getCampus();

			String ppt_name =  request.getParameter("ppt_name");
			String uuid =  request.getParameter("uuid");
			String uuids =  request.getParameter("uuids");
			String introduce =  request.getParameter("introduce");
			String category =  request.getParameter("category");
			String price =  request.getParameter("price");
			String type =  request.getParameter("type");
            String size =  request.getParameter("size");

			Float size_limit = 0.0f;
			List<PptMenu> pptMenus = dao.getPptMenuCategory(studio,campus,type);
			if(pptMenus.size() > 0){
				PptMenu pptMenu = pptMenus.get(0);
				size_limit = pptMenu.getSize_limit();
			}

			PptMenu pptMenu = new PptMenu();
			pptMenu.setStudio(studio);
			pptMenu.setCampus(campus);
			pptMenu.setPpt_name(ppt_name);
			pptMenu.setUuids(uuids);
			pptMenu.setCategory(category);
			pptMenu.setIntroduce(introduce);
			pptMenu.setCreate_time(create_time);
			pptMenu.setPrice(Float.parseFloat(price));
			pptMenu.setUuid(uuid);
			pptMenu.setType(type);
			pptMenu.setSize_limit(size_limit);

			dao.insertPptMenu(pptMenu);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return 1;
	}

	@RequestMapping("/insertDeparture")
	@ResponseBody
	public int insertDeparture(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		try {
			String openid =  request.getParameter("openid");
			List<User> users =dao.getUser(openid);
			User user = users.get(0);
			String studio = user.getStudio();
			String campus = user.getCampus();

			String student_name =  request.getParameter("student_name");
			String subject =  request.getParameter("subject");
			String class_number =  request.getParameter("class_number");
			String mark =  request.getParameter("mark");

			Departure departure = new Departure();
			departure.setStudio(studio);
			departure.setCampus(campus);
			departure.setStudent_name(student_name);
			departure.setSubject(subject);
			departure.setClass_number(class_number);
			departure.setMark(mark);
			departure.setCreate_time(create_time);

			int res = dao.insertDeparture(departure);
			if(res>0){
				loginService.sendDepartureNotice(student_name,studio,campus);
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		return 1;
	}

	@RequestMapping("/insertLibrary")
	@ResponseBody
	public int insertLibrary(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		try {
			String menu_id = request.getParameter("menu_id");
			String file_name = request.getParameter("file_name");
			String size =  request.getParameter("size");

			Library library = new Library();
			library.setMenu_id(menu_id);
			library.setFile_name(file_name);
			library.setSize(Float.parseFloat(size));
			library.setCreate_time(create_time);

			dao.insertLibrary(library);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return 1;
	}

	@RequestMapping("/insertNote")
	@ResponseBody
	public int insertNote(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		String studio =  request.getParameter("studio");
		String student_name =  request.getParameter("student_name");
		String note_content =  request.getParameter("note_content");
		String subject =  request.getParameter("subject");

		try {
			Note note = new Note();
			note.setStudio(studio);
			note.setSubject(subject);
			note.setStudent_name(student_name);
			note.setCreate_time(create_time);
			note.setNote_content(note_content);
			dao.insertNote(note);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return 1;
	}

	@RequestMapping("/insertLessonPackage")
	@ResponseBody
	public int insertLessonPackage(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		String studio =  request.getParameter("studio");
		String student_name =  request.getParameter("student_name");
		String mark =  request.getParameter("mark");
		String openid =  request.getParameter("openid");
		List<User> list = dao.getUser(openid);
		String campus = list.get(0).getCampus();
		String nick_name = list.get(0).getNick_name();

		String total_money =  request.getParameter("total_money");
		if(total_money == null || total_money.isEmpty() || "undefined".equals(total_money)){
			total_money = "0";
		}
		String discount_money =  request.getParameter("discount_money");
		if(discount_money == null || discount_money.isEmpty() || "undefined".equals(discount_money)){
			discount_money = "0";
		}

		String start_date =  request.getParameter("start_date");
		if(start_date == null || start_date.isEmpty() || "undefined".equals(start_date)){
			start_date = create_time;
		}
		String end_date =  request.getParameter("end_date");
		if(end_date == null || end_date.isEmpty() || "undefined".equals(end_date)){
			end_date = create_time;
		}

		String all_lesson =  request.getParameter("all_lesson");
		if(all_lesson == null || all_lesson.isEmpty() || "undefined".equals(all_lesson)){
			all_lesson = "0";
		}
		String give_lesson =  request.getParameter("give_lesson");
		if(give_lesson == null || give_lesson.isEmpty() || "undefined".equals(give_lesson)){
			give_lesson = "0";
		}
		String subject =  request.getParameter("subject");

		try {
			LessonPackage lessonPackage = new LessonPackage();
			lessonPackage.setStudent_name(student_name);
			lessonPackage.setTotal_money(Float.parseFloat(total_money));
			lessonPackage.setDiscount_money(Float.parseFloat(discount_money));
			lessonPackage.setMark(mark);
			lessonPackage.setStart_date(start_date);
			lessonPackage.setEnd_date(end_date);
			lessonPackage.setCampus(campus);
			lessonPackage.setStudio(studio);
			lessonPackage.setSubject(subject);
			lessonPackage.setCreate_time(create_time);
			lessonPackage.setAll_lesson(Float.parseFloat(all_lesson));
			lessonPackage.setGive_lesson(Float.parseFloat(give_lesson));
			lessonPackage.setNick_name(nick_name);

			dao.insertLessonPackage(lessonPackage);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return 1;
	}

	@RequestMapping("/deleteLesson")
	@ResponseBody
	public int deleteLesson(String id,String role,String studio,String openid,String student_name){
		try {
			loginService.deleteLesson(id,role,studio,openid,student_name);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	@RequestMapping("/deleteFileByType")
	@ResponseBody
	public int deleteFileByType(String type,String file_name,String studio,String library_id){
		try {
			studio = studio.replace("/","");
			//获取类路径
			String path = "/data/disk/upload" + type + "/" + studio;

			File temp = new File(path, file_name);
			temp.delete();

			dao.deleteLibraryId(library_id);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	@RequestMapping("/recoverLesson")
	@ResponseBody
	public int recoverLesson(String id,String studio,String openid,String type){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd");//设置日期格式
		String today_time = df.format(new Date());
		try {
			List<Lesson> lessons = dao.getLessonById(id);
			Lesson lesson = lessons.get(0);
			String subject = lesson.getSubject();
			String campus = lesson.getCampus();
			String student_name = lesson.getStudent_name();

			if("恢复".equals(type)){
				dao.recoverLesson(id,studio,today_time);
			}else if("永久删除".equals(type)){
				dao.deleteLessonForever(id,studio);
			}

		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
		return 1;
	}

	@RequestMapping("/deleteLessonPackage")
	@ResponseBody
	public int deleteLessonPackage(Integer id,String type){
		try {
			loginService.deleteLessonPackage(id,type);
		} catch (Exception e) {
			return 0;
		}
		return 1;
	}

	//	推送图片
	@RequestMapping("/push_photo")
	@ResponseBody
	public String push_photo(HttpServletRequest request, HttpServletResponse response){

		//获取图片
		MultipartHttpServletRequest req = (MultipartHttpServletRequest)request;
		MultipartFile multipartFile = req.getFile("photo");
		String class_name =  request.getParameter("class_name");
		String class_target =  request.getParameter("class_target");

		//获取类路径
		String res = null;
		String p_path = null;
        String bak_path = null;
		String path = "/data/disk";
        String path_bak = "/databak_bucket";
		UUID uuid = UUID.randomUUID();
		if("相框模板".equals(class_target)){
			p_path = path +"/uploadimages/"+ class_name + ".png";
            bak_path = path_bak +"/uploadimages/"+ class_name + ".png";
		}else if("录音文件".equals(class_target)){
			p_path = path +"/uploadMP3/"+ uuid + ".mp3";
            bak_path = path_bak +"/uploadMP3/"+ uuid + ".mp3";
		}else if("AI问答".equals(class_target)){
			p_path = path +"/uploadAIAsk/"+ uuid + ".png";
		}else {
			p_path = path +"/uploadimages/"+ uuid + ".png";
            bak_path = path_bak +"/uploadimages/"+ uuid + ".png";
		}

		//保存图片
		try {
			// 文件只读取一次
			byte[] bytes = multipartFile.getBytes();

			// 保存主文件
			File mainFile = new File(p_path);
			File mainDir = mainFile.getParentFile();

			if (!mainDir.exists()) {
				mainDir.mkdirs();
			}

			Files.write(mainFile.toPath(), bytes);

			// 保存备份文件
			if (bak_path != null) {

				File backupFile = new File(bak_path);
				File backupDir = backupFile.getParentFile();

				if (!backupDir.exists()) {
					backupDir.mkdirs();
				}

				Files.write(backupFile.toPath(), bytes);
			}


//			multipartFile.transferTo(new File(p_path));
//            // 备份数据
//			if(!"AI问答".equals(class_target)){
//				multipartFile.transferTo(new File(bak_path));
//			}
		} catch (IOException e) {
			e.printStackTrace();
		}

		res = p_path;

		return res;
	}

	//	推送视频
	@RequestMapping("/push_video")
	@ResponseBody
	public String push_video(HttpServletRequest request, HttpServletResponse response){
//		String path = System.getProperty("user.dir");
		String path = "/data/disk";
		//获取图片
		MultipartHttpServletRequest req = (MultipartHttpServletRequest)request;
		MultipartFile multipartFile = req.getFile("video");
		String studio =  request.getParameter("studio");
		String d_path = path +"/uploadVideo/"+ studio + "/" ;
		File file = new File(d_path);
		if (!file.exists()){ //如果不存在
			boolean dr = file.mkdirs(); //创建目录
		}

		//获取类路径
		String p_path = null;
		UUID uuid = UUID.randomUUID();
		p_path = path +"/uploadVideo/"+ studio + "/" + uuid + ".mp4";
        String bak_path = "/databak_bucket/uploadVideo/all_video/"+ uuid + ".mp4";

		//保存图片
		try {
			multipartFile.transferTo(new File(p_path));
            // 数据备份
            multipartFile.transferTo(new File(bak_path));
		} catch (IOException e) {
			e.printStackTrace();
		}
		return p_path;
	}

	@RequestMapping("/downloadLesson")
	@ResponseBody
	public String downloadLesson(String studio,String openid){
		String path = "/data";
//		studio = studio.replace("/","");
		String d_path = path +"/downloadLesson/all_lesson/";
		File file = new File(d_path);

		if (!file.exists()){ //如果不存在
			file.mkdirs(); //创建目录
		}

		String[] content = file.list();//取得当前目录下所有文件和文件夹
		for(String name : content){
			File temp = new File(d_path, name);
			temp.delete();
		}

		//获取类路径
		String p_path = null;
		p_path = path +"/downloadLesson/all_lesson/"+ openid + ".xls";
		BufferedWriter bw = null;

		//保存csv
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			List<Lesson> lessons = dao.getLesson(studio,campus);
			bw = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(p_path),"UTF-8"));
			bw.write("科目,学生名,总课时,余课时,消课时,积分,单价");
			bw.newLine();
			for(int i=0; i<lessons.size(); i++){
				Lesson lesson  = lessons.get(i);
				String subject = lesson.getSubject();
				String student_name = lesson.getStudent_name();
				String total_amount = lesson.getTotal_amount().toString();
				String left_amount = lesson.getLeft_amount().toString();
				String points = lesson.getPoints().toString();
				Integer is_combine = lesson.getIs_combine();
				String related_id = lesson.getRelated_id();
				String my_id = lesson.getId();

				Float total = 0.0f;
				Float disc = 0.0f;
				Float all_lesson = 0.0f;
				Float give_lesson = 0.0f;
				List<LessonPackage> lessonPackages = null;
				// 判断课包是否合并
				if(is_combine == 0){
					lessonPackages = dao.getLessonPackageByStudentSubject(student_name,studio,campus,subject);
				}else if (is_combine == 1){
					lessonPackages = dao.getLessonPackageByStudentCombine(student_name,studio,campus);
				}
				// 寻找其他关联课包
				if(!"no_id".equals(related_id)){
					String[] related_id_list = related_id.split(",");
					for(int j=0;j < related_id_list.length; j++){
						String id_get = related_id_list[j];
						if(id_get != null && id_get != "" && !my_id.equals(id_get)) {
							List<Lesson> lessons_re = dao.getLessonById(id_get);
							if(lessons_re.size()>0){
								Lesson lesson_re = lessons_re.get(0);
								String student_name_get = lesson_re.getStudent_name();
								String subject_re = lesson_re.getSubject();
								List<LessonPackage> lessonPackages_re = dao.getLessonPackageByStudentSubject(student_name_get, studio, campus, subject_re);
								lessonPackages.addAll(lessonPackages_re);
							}
						}
					}
				}
				// 课包汇总
				if(lessonPackages.size()>0){
					for(int j = 0; j < lessonPackages.size(); j++){
						LessonPackage lessonPackage = lessonPackages.get(j);
						total = total + lessonPackage.getTotal_money();
						disc = disc + lessonPackage.getDiscount_money();
						all_lesson = all_lesson + lessonPackage.getAll_lesson();
						give_lesson = give_lesson + lessonPackage.getGive_lesson();
					}
				}
				// 计算平均单价
				Float price = (total-disc)/(all_lesson + give_lesson);

				//计算消课时
				Float consume_amount = 0.0f;
				if (is_combine == 0) {
					List<SignUp> signUps = dao.getSignUp(student_name,studio,subject,campus);
					if(signUps.size() > 0) {
						consume_amount = dao.getAllSignUpByStudent(studio, subject, campus, student_name);
					}
				} else if (is_combine == 1) {
					consume_amount = dao.getAllSignUpByStudentCombine(studio, campus, student_name);
					if(consume_amount == null){
						consume_amount = 0.0f;
					}
				}

				DecimalFormat df = new DecimalFormat("0.00");
				bw.write(subject + "," + student_name + "," + total_amount + ","+ left_amount + ","+ consume_amount + ","+ points + "," +df.format(price));
				bw.newLine();
			}

		} catch (IOException e) {
			e.printStackTrace();
		}finally {
			try {
				if(bw != null){
					bw.flush();
					bw.close();
				}
			} catch (IOException e) {
				throw new RuntimeException(e);
			}
		}
		return p_path;
	}

	//	推送文件
	@RequestMapping("/push_file")
	@ResponseBody
	public String push_file(HttpServletRequest request, HttpServletResponse response){

		//获取图片
		MultipartHttpServletRequest req = (MultipartHttpServletRequest)request;
		MultipartFile multipartFile = req.getFile("file");
		String file_name =  request.getParameter("file_name");

		//获取类路径
//		String path = System.getProperty("user.dir");
		String path = "/data";
		String p_path = path +"/uploadfiles/"+ file_name;

		//保存图片
		try {
			multipartFile.transferTo(new File(p_path));
		} catch (IOException e) {
			e.printStackTrace();
		}
		return p_path;
	}

	//	推送文件
	@RequestMapping("/push_excel")
	@ResponseBody
	public String push_excel(HttpServletRequest request, HttpServletResponse response){

		//获取图片
		MultipartHttpServletRequest req = (MultipartHttpServletRequest)request;
		MultipartFile multipartFile = req.getFile("file");
		String file_name =  request.getParameter("file_name");
		String studio =  request.getParameter("studio");
		studio = studio.replace("/","");

		//获取类路径
		String path_1 = "/data/uploadexcel/" + studio;
		String p_path = "/data/uploadexcel/" + studio +"/"+ file_name;


		try {
			java.io.File myFilePath = new java.io.File(path_1);
			String[] tempList = myFilePath.list();
			File temp = null;
			if(!myFilePath.exists()){
				myFilePath.mkdir();
			}else {
				for (int i = 0; i < tempList.length; i++) {
					temp = new File(path_1 + "/" + tempList[i]);
					temp.delete();
				}
			}

			multipartFile.transferTo(new File(p_path));

		} catch (Exception e) {
			e.printStackTrace();
		}

		return p_path;
	}

	@RequestMapping("/uploadFileByType")
	@ResponseBody
	public String uploadFileByType(HttpServletRequest request, HttpServletResponse response){

		//获取图片
		MultipartHttpServletRequest req = (MultipartHttpServletRequest)request;
		MultipartFile multipartFile = req.getFile("file");
		String file_name =  request.getParameter("file_name");
		String studio =  request.getParameter("studio");
		String type =  request.getParameter("type");
		studio = studio.replace("/","");

		//获取类路径
		String path = "/data/disk/upload" + type + "/" + studio;
		String file_path = "/data/disk/upload" + type + "/" + studio +"/"+ file_name;

		try {
			java.io.File myFilePath = new java.io.File(path);
			if(!myFilePath.exists()){
				myFilePath.mkdir();
			}

			multipartFile.transferTo(new File(file_path));

		} catch (Exception e) {
			e.printStackTrace();
		}

		return file_path;
	}

	@RequestMapping("/downloadFileByType")
	@ResponseBody
	public ResponseEntity<byte[]> downloadFileByType(HttpServletRequest request, HttpServletResponse response) throws IOException{
		String file_name =  request.getParameter("file_name");
		String studio =  request.getParameter("studio");
		String type =  request.getParameter("type");
		studio = studio.replace("/","");

		//获取类路径
		String file_path = "/data/disk/upload" + type + "/" + studio +"/"+ file_name;

		File file = new File(file_path);
		if(file.exists()){
			org.springframework.http.HttpHeaders headers = new HttpHeaders();
			headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
			headers.setContentDispositionFormData("attachment", file.getName());
			return new ResponseEntity<byte[]>(FileUtils.readFileToByteArray(file),headers, HttpStatus.OK);
		}else{
			System.out.println("文件不存在,请重试...");
			return null;
		}
	}


	@RequestMapping("/get_file")
	@ResponseBody
	public ResponseEntity<byte[]> get_file(HttpServletRequest request, HttpServletResponse response) throws IOException{
		String file_name =  request.getParameter("file_name");
//		String path = System.getProperty("user.dir");
		String path = "/data";
		String p_path = path +"/uploadfiles/"+ file_name;
		File file = new File(p_path);
		if(file.exists()){
			org.springframework.http.HttpHeaders headers = new HttpHeaders();
			headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
			headers.setContentDispositionFormData("attachment", file.getName());
			return new ResponseEntity<byte[]>(FileUtils.readFileToByteArray(file),headers, HttpStatus.OK);
		}else{
			System.out.println("文件不存在,请重试...");
			return null;
		}
	}

	@RequestMapping("/get_download")
	@ResponseBody
	public ResponseEntity<byte[]> get_download(HttpServletRequest request, HttpServletResponse response) throws IOException{
		String path =  request.getParameter("path");
		File file = new File(path);
		if(file.exists()){
			org.springframework.http.HttpHeaders headers = new HttpHeaders();
			headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
			headers.setContentDispositionFormData("attachment", file.getName());
			return new ResponseEntity<byte[]>(FileUtils.readFileToByteArray(file),headers, HttpStatus.OK);
		}else{
			System.out.println("文件不存在,请重试...");
			return null;
		}
	}

	@RequestMapping("/getDownloadDataByType")
	@ResponseBody
	public ResponseEntity<byte[]> getDownloadDataByType(HttpServletRequest request, HttpServletResponse response) throws IOException{
		String openid =  request.getParameter("openid");
		String student_name =  request.getParameter("student_name");
		String subject =  request.getParameter("subject");
		String studio =  request.getParameter("studio");
		String type =  request.getParameter("type");
		String duration =  request.getParameter("duration_time");
		if(duration == null || duration.isEmpty() || "undefined".equals(duration)){
			duration = "2001-01-01_2100-01-01";
		}

		studio = studio.replace("/","");
		String path = "/data/downloadData/"+ studio + "/"+ openid + "/"+ type + ".xls" ;

		if("all_sign".equals(type) || "single_sign".equals(type)){
			loginService.getSignUpByAll(studio,openid,duration,type,student_name,subject);
		}

		if("all_lesson".equals(type)){
			loginService.getLessonPackageByAll(studio,openid);
		}

		File file = new File(path);
		if(file.exists()){
			org.springframework.http.HttpHeaders headers = new HttpHeaders();
			headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
			headers.setContentDispositionFormData("form", file.getName());
			return new ResponseEntity<byte[]>(FileUtils.readFileToByteArray(file),headers, HttpStatus.OK);
		}else{
			System.out.println("文件不存在,请重试...");
			return null;
		}
	}

	@RequestMapping("/downloadFile")
	@ResponseBody
	public ResponseEntity<byte[]> downloadFile(HttpServletRequest request, HttpServletResponse response) throws IOException{
		String file_name =  request.getParameter("file_name");
		String studio =  request.getParameter("studio");
		String path = "/data/disk/uploadteach/"+ studio + "/" + file_name;
		File file = new File(path);
		if(file.exists()){
			org.springframework.http.HttpHeaders headers = new HttpHeaders();
			headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
			headers.setContentDispositionFormData("file_name", file.getName());
			return new ResponseEntity<byte[]>(FileUtils.readFileToByteArray(file),headers, HttpStatus.OK);
		}else{
			System.out.println("文件不存在,请重试...");
			return null;
		}
	}

	@RequestMapping("/client_batch")
	@ResponseBody
	public String client_batch(String studio,String openid) throws IOException{
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳
		String path = "/data";
		String path_1 = path +"/uploadexcel/" + studio.replace("/","") ;
		java.io.File myFilePath = new java.io.File(path_1);
		String[] tempList = myFilePath.list();
		File temp = new File(path_1 + "/" + tempList[0]);

		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			String nick_name = list_user.get(0).getNick_name();
			String student_name = null;
			String content = "未沟通";
			String uuids = "no_id";
			String phone_number = "无";
			String teacher = "无";
			String age = "无";
			String subject = "无";
			String birthday = "无";
			String mark = "无";

			Workbook book=Workbook.getWorkbook(temp);
			Sheet sheet=book.getSheet(0);
			for(int i=1;i<sheet.getRows();i++){
				Cell cell_get=sheet.getCell(0, i);
				try {
					if(!cell_get.getContents().isEmpty()){
						for(int j=0;j<sheet.getColumns();j++){
							Cell cell=sheet.getCell(j, i);
							if(0==j){
								subject = cell.getContents();
							}else if(1==j){
								student_name = cell.getContents();
							}else if(2==j){
								age =cell.getContents();
							}else if(3==j){
								birthday =cell.getContents();
							}else if(4==j){
								phone_number =cell.getContents();
							}else if(5==j){
								teacher =cell.getContents();
							}else if(6==j){
								mark =cell.getContents();
							}
						}

						CommunicateRecord communicateRecord = new CommunicateRecord();
						communicateRecord.setStudio(studio);
						communicateRecord.setCampus(campus);
						communicateRecord.setStudent_name(student_name);
						communicateRecord.setContent(content);
						communicateRecord.setOpenid(openid);
						communicateRecord.setNick_name(nick_name);
						communicateRecord.setCreate_time(create_time);
						communicateRecord.setUuids(uuids);
						communicateRecord.setPhone_number(phone_number);
						communicateRecord.setTeacher(teacher);
						communicateRecord.setSubject(subject);
						communicateRecord.setAge(age);
						communicateRecord.setBirthday(birthday);
						communicateRecord.setMark(mark);

						dao.insertCommunicateRecord(communicateRecord);
					}
				} catch (NumberFormatException e) {
//					throw new RuntimeException(e);
				}
			}

		} catch (BiffException e) {
			throw new RuntimeException(e);
		}


		return "push massage successfully";
	}

	@RequestMapping("/submit_batch")
	@ResponseBody
	public String submit_batch(String studio,String openid) throws IOException{
		Calendar cal = Calendar.getInstance();
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳
		try {
			cal.setTime(df.parse(create_time));
		} catch (ParseException e) {
			e.printStackTrace();
		}

		String subject =null;
		String student_name =null;
		String total_amount= "0";
		String left_amount= "0";
		String gift_name =null;
		String gift_amount = "0";
		String points = "\t\tstudio = studio.replace(\"/\",\"\");\n0";
		String path = "/data";
		String path_1 = path +"/uploadexcel/" + studio.replace("/","") ;
		java.io.File myFilePath = new java.io.File(path_1);
		String[] tempList = myFilePath.list();
		File temp = new File(path_1 + "/" + tempList[0]);
		try {
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			String nick_name = list_user.get(0).getNick_name();
			Workbook book=Workbook.getWorkbook(temp);
			Sheet sheet=book.getSheet(0);
			for(int i=1;i<sheet.getRows();i++){
				LessonPackage lessonPackage = new LessonPackage();
				lessonPackage.setCreate_time(create_time);
				lessonPackage.setStart_date(create_time);
				lessonPackage.setEnd_date(create_time);
				lessonPackage.setMark("批量录入");
				lessonPackage.setStudio(studio);
				lessonPackage.setCampus(campus);
				lessonPackage.setTotal_money(0.0f);
				lessonPackage.setDiscount_money(0.0f);
				lessonPackage.setAll_lesson(0.0f);
				lessonPackage.setGive_lesson(0.0f);
				lessonPackage.setNick_name(nick_name);

				Gift gift = new Gift();
				gift.setCreate_time(create_time);
				gift.setStudio(studio);
				gift.setStatus(0);
				gift.setCampus(campus);
				gift.setExpired_time(create_time);

				SignUp signUp = new SignUp();
				signUp.setStudio(studio);
				signUp.setSign_time(create_time);
				signUp.setMark("录前消课");
				signUp.setCount(0.0f);
				signUp.setTeacher(nick_name);
				signUp.setCreate_time(create_time);
				signUp.setDuration("00:00:00");
				signUp.setClass_number("无班号");
				signUp.setCampus(campus);

				Lesson lesson =new Lesson();
				lesson.setCreate_time(create_time);
				lesson.setStudio(studio);
				lesson.setMinus(1.0f);
				lesson.setCoins(0.0f);
				lesson.setPrice(0.0f);
				lesson.setTotal_money(0.0f);
				lesson.setDiscount_money(0.0f);
				lesson.setPoints(0);
				lesson.setCampus(campus);
				Cell cell_get=sheet.getCell(0, i);
				try {
					if(!cell_get.getContents().isEmpty()){
						for(int j=0;j<sheet.getColumns();j++){
							Cell cell=sheet.getCell(j, i);
							if(0==j){
								subject = cell.getContents();
								lesson.setSubject(subject);
								lessonPackage.setSubject(subject);
								signUp.setSubject(subject);
							}else if(1==j){
								student_name = cell.getContents();
								lesson.setStudent_name(student_name);
								gift.setStudent_name(student_name);
								lessonPackage.setStudent_name(student_name);
								signUp.setStudent_name(student_name);
							}else if(2==j){
								total_amount =cell.getContents();
								if(!total_amount.isEmpty()){
									lesson.setTotal_amount(Float.parseFloat(total_amount));
								}else{
									lesson.setTotal_amount(0.0f);
								}
							}else if(3==j){
								left_amount = cell.getContents();
								if(!left_amount.isEmpty()){
									lesson.setLeft_amount(Float.parseFloat(left_amount));
								}else{
									lesson.setLeft_amount(0.0f);
								}
							}else if (4==j){
                                String total_money =cell.getContents();
                                if(!total_money.isEmpty()){
                                    lessonPackage.setTotal_money(Float.parseFloat(total_money));
                                }

							}else if(5==j){
                                String discount_money =cell.getContents();
                                if(!discount_money.isEmpty()){
                                    lessonPackage.setDiscount_money(Float.parseFloat(discount_money));
                                }
							}else if(6==j){
                                String all_lesson =cell.getContents();
                                if(!all_lesson.isEmpty()){
                                    lessonPackage.setAll_lesson(Float.parseFloat(all_lesson));
                                }
							}else if(7==j){
                                String give_lesson =cell.getContents();
                                if(!give_lesson.isEmpty()){
                                    lessonPackage.setGive_lesson(Float.parseFloat(give_lesson));
                                }
							}else if(8==j){
                                String mark =cell.getContents();
                                if(!mark.isEmpty()){
                                    lessonPackage.setMark(mark);
                                }
							}else if(9==j){
                                String start_date =cell.getContents();
                                if(!start_date.isEmpty()){
                                    lessonPackage.setStart_date(start_date);
                                }
							}else if(10==j){
                                String end_date =cell.getContents();
                                if(!end_date.isEmpty()){
                                    lessonPackage.setEnd_date(end_date);
                                }
							}else if(11==j){
                                String age =cell.getContents();
                                if(!age.isEmpty()){
                                    lesson.setAge(age);
                                }
							}else if(12==j){
                                String phone_number =cell.getContents();
                                if(!phone_number.isEmpty()){
                                    lesson.setPhone_number(phone_number);
                                }
							}
							else if(13==j){
                                gift_name = cell.getContents();
                                gift.setGift_name(gift_name);
							}else if(14==j){
                                gift_amount =cell.getContents();
                                if(!gift_amount.isEmpty()){
                                    gift.setGift_amount(Integer.parseInt(gift_amount));
                                }else{
                                    gift.setGift_amount(0);
                                }
							}else if(15==j){
                                String expired_days = null;
                                expired_days = cell.getContents();
                                if(!expired_days.isEmpty()){
                                    Calendar cal_get = Calendar.getInstance();
                                    SimpleDateFormat df_get = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
                                    cal_get.add(cal_get.DATE,Integer.parseInt(expired_days));
                                    String expired_time = df_get.format(cal_get.getTime());
                                    gift.setExpired_time(expired_time);
                                }
							}else if(16==j){
                                points =cell.getContents();
                                if(!points.isEmpty()){
                                    lesson.setPoints(Integer.parseInt(points));
                                }
                            }

						}
					}
				} catch (NumberFormatException e) {
//					throw new RuntimeException(e);
				}

//				课时处理
				if(student_name != null){
					List<Lesson> lessons_get = dao.getLessonByNameSubject(student_name,studio,subject,campus);
					if(lessons_get.size()==0){
                        lesson.setPoint_status(0);
						loginService.insertLesson(lesson);
					}else{
						loginService.updateLesson(lesson,0.0f,0.0f,"全科目",campus);
					}
				}

//				礼物处理
				if (!gift.getGift_name().isEmpty()){
					loginService.insertGift(gift);
				}

//				课包处理
				Float all_lesson = lessonPackage.getAll_lesson();
				Float give_lesson = lessonPackage.getGive_lesson();
				Float total_amount_get = lesson.getTotal_amount();
				if(all_lesson == 0.0f && give_lesson == 0.0f){
					lessonPackage.setAll_lesson(total_amount_get);
				}
				if (lessonPackage.getAll_lesson() != 0.0f){
					List<LessonPackage> lessonPackages_list = dao.getLessonPackageByStudentSubjectBatch(student_name,studio,campus,subject);
					if(lessonPackages_list.size()==0){
						dao.insertLessonPackage(lessonPackage);
					}else{
						dao.updateLessonPackageByStudent(lessonPackage.getTotal_money(),lessonPackage.getDiscount_money(),lessonPackage.getAll_lesson(),lessonPackage.getGive_lesson(),student_name,studio,campus,subject);
					}
				}

//				录前消课
				if(lesson.getTotal_amount() - lesson.getLeft_amount() > 0.0f){
					List<SignUp> signUps_list = dao.getSignUpByBacth(student_name,studio,subject,campus);
					Float count = lesson.getTotal_amount() - lesson.getLeft_amount();
					if(signUps_list.size()==0){
						signUp.setCount(count);
						signUp.setPackage_id("0");
						List<LessonPackage> packages = dao.getLessonPackage(student_name,studio,campus,subject);
						if(packages.size() > 0){
							String package_id_get = packages.get(0).getId();
							signUp.setPackage_id(package_id_get);
						}
						signUp.setClass_id("0");
						loginService.insertSignUp(signUp);
					}else {
						dao.updateSignUpByBacth(count,studio,student_name,subject,campus);
					}
				}
			}

		} catch (BiffException e) {
//			e.printStackTrace();
			return "skip null successfully";
		}finally {
			for(String name : tempList){
				File temp_delete = new File(path_1 + "/" + name);
				temp_delete.delete();
			}
		}

		return "push massage successfully";
	}

	//	推送
	@RequestMapping("/push")
	@ResponseBody
	public String push(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		//获取积极度
		String positive_get = request.getParameter("positive");
		if(positive_get == null || positive_get.isEmpty() || "undefined".equals(positive_get)){
			positive_get = "积极性_1";
		}

		//获取纪律性
		String discipline_get = request.getParameter("discipline");
		if(discipline_get == null || discipline_get.isEmpty() || "undefined".equals(discipline_get)){
			discipline_get = "纪律性_1";
		}

		//获取开心值
		String happiness_get = request.getParameter("happiness");
		if(happiness_get == null || happiness_get.isEmpty() || "undefined".equals(happiness_get)){
			happiness_get = "开心值_1";
		}

		//获取音频路径
		String mp3_url = request.getParameter("mp3_url");
		if(mp3_url == null || mp3_url.isEmpty() || "undefined".equals(mp3_url)){
			mp3_url = "no_mp3_url";
		}

		//获取文字
		String comment = request.getParameter("comment");
		if(comment == null || comment.isEmpty() || "undefined".equals(comment)){
			comment = "no_comment";
		}

		//获取学生名字
		String student_name = request.getParameter("student_name");
		if(student_name == null || student_name.isEmpty() || "undefined".equals(student_name)){
			student_name = "no_student_name";
		}

		//获取课堂名称
		String class_name = request.getParameter("class_name");
		if(class_name == null || class_name.isEmpty() || "undefined".equals(class_name)){
			class_name = "no_class_name";
		}

		//获取课堂目标
		String class_target = request.getParameter("class_target");

		String id = request.getParameter("id");
		if(id == null || id.isEmpty() || "undefined".equals(id)){
			id = "noid";
		}

		String uuids = request.getParameter("uuids");
		if(uuids == null || uuids.isEmpty() || "undefined".equals(uuids)){
			uuids = "no_uuids";
		}

		String vuuid = request.getParameter("vuuid");
		if(vuuid == null || vuuid.isEmpty() || "undefined".equals(vuuid)){
			vuuid = "no_vuuids";
		}

		//获取课堂时间
		String duration = request.getParameter("duration");
		if(duration == null || duration.isEmpty() || "undefined".equals(duration)){
			duration = "00:00-00:00";
		}

		//获取时间
		String date_time = request.getParameter("date_time");
		if(date_time == null || date_time.isEmpty() || "undefined".equals(date_time)){
			date_time = create_time;
		}else {
			date_time = date_time + " 00:00:00";
		}

		String class_target_bak = class_target;
		try {
			String class_target_bak_get = request.getParameter("class_target_bak");
			if(!class_target_bak_get.isEmpty()){
				class_target_bak = class_target_bak_get;
			}
		} catch (Exception e) {
//			e.printStackTrace();
		}

		String type = request.getParameter("type");
		if(type == null || type.isEmpty() || "undefined".equals(type)){
			type = "其他";
		}

		String subject = request.getParameter("subject");
		if(subject == null || subject.isEmpty() || "undefined".equals(subject)){
			subject = "未知";
		}

		String class_number = request.getParameter("class_number");
		if(class_number == null || class_number.isEmpty() || "undefined".equals(class_number)){
			class_number = "未知";
		}

		String openid = request.getParameter("openid");
		List<User> list_user = dao.getUser(openid);
		String studio = list_user.get(0).getStudio();
		String campus = list_user.get(0).getCampus();

		Message message =new Message();
		message.setComment(comment);
		message.setStudent_name(student_name);
		message.setCreate_time(date_time);
		message.setClass_name(class_name);
		message.setClass_target(class_target);
		message.setClass_target_bak(class_target_bak);
		message.setStudio(studio);
		message.setDuration(duration);
		message.setPositive(positive_get);
		message.setDiscipline(discipline_get);
		message.setHappiness(happiness_get);
		message.setMp3_url(mp3_url);
		message.setUuids(uuids);
		message.setCampus(campus);
		message.setVuuid(vuuid);
		message.setOpenid(openid);
		message.setType(type);
		message.setSubject(subject);
		message.setClass_number(class_number);

		if("课程体系".equals(class_target) || "环境".equals(class_target) || "广告".equals(class_target) ){
			if("noid".equals(id)){
				try {
					loginService.push(message);
				} catch (Exception e) {
					throw new RuntimeException(e);
				}
			}else{
				List<Message> list = dao.getUuidById(Integer.parseInt(id));
				String uuids_get = list.get(0).getUuids().replace("\"","").replace("[","").replace("]","");
				String uuids_add = uuids.replace("\"","").replace("[","").replace("]","");
				String[] result1 = uuids_get.split(",");
				String[] result2 = uuids_add.split(",");
				List<String> list_new = new ArrayList<>();
				for(int i =0;i<result1.length;i++){
					list_new.add(result1[i]);
				}
				for(int i =0;i<result2.length;i++){
					list_new.add(result2[i]);
				}
				dao.updateUuids(Integer.parseInt(id),studio,list_new.toString().replace(" ",""),"no_id");
			}
		}else{
			try {
				if("礼品乐园".equals(class_target)){
					dao.deleteStudentPhoto(student_name,studio);
				}
				if("主页".equals(class_target)){
					dao.deleteHome(studio);
				}
				loginService.push(message);
			} catch (Exception e) {
				e.printStackTrace();
			}
		}

		return "push massage successfully";
	}

	@RequestMapping("/updateCommentUuid")
	@ResponseBody
	public String updateCommentUuid(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		//获取课堂目标,更新社群信息
		String class_target = request.getParameter("class_target");

		String type = request.getParameter("type");

		String id = request.getParameter("id");
		if(id == null || id.isEmpty() || "undefined".equals(id)){
			id = "noid";
		}

		String content = request.getParameter("content");
		if(content == null || content.isEmpty() || "undefined".equals(content)){
			content = "no_uuids";
		}

		String openid = request.getParameter("openid");
		List<User> list_user = dao.getUser(openid);
		String studio = list_user.get(0).getStudio();
		String campus = list_user.get(0).getCampus();

		Message message =new Message();
		message.setClass_target(class_target);
		message.setClass_target_bak(class_target);
		message.setStudio(studio);
		message.setCampus(campus);
		message.setOpenid(openid);
		message.setCreate_time(create_time);
		message.setId(id);

		try {
			if("社群码".equals(class_target)){
				if("noid".equals(id)){
					loginService.push(message);
				}else{
					if("uuids".equals(type)){
						message.setUuids(content);
						dao.updateUuids(Integer.parseInt(id),studio,content,"no_id");
					}else if("comment".equals(type)){
						message.setComment(content);
						dao.updateComment(message);
					}
				}
			}else if("库存".equals(class_target)){
				List<GiftList> giftLists = dao.getGiftListById(id);
				GiftList giftList = giftLists.get(0);
				giftList.setAmount(Integer.parseInt(content));
				dao.updateGiftDetail(giftList);
			}

		} catch (Exception e) {
			e.printStackTrace();
		}

		return "push massage successfully";
	}

	@RequestMapping("/updateExchangeByOpenid")
	@ResponseBody
	public String updateExchangeByOpenid(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		//更改入群状态
		String openid = request.getParameter("openid");
		try {
			dao.updateExchangeByOpenid(openid,1);
		} catch (Exception e) {
			e.printStackTrace();
		}

		return "push massage successfully";
	}

	//	推送
	@RequestMapping("/insertPost")
	@ResponseBody
	public String insertPost(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		//获取
		String openid = request.getParameter("openid");
		String uuids = request.getParameter("uuids");
		String content = request.getParameter("content");
		String studio = request.getParameter("studio");
		String is_private = request.getParameter("is_private");

		Post post = new Post();
		post.setOpenid(openid);
		post.setUuids(uuids);
		post.setContent(content);
		post.setStudio(studio);
		post.setCreate_time(create_time);
		post.setIs_private(is_private);

		try {
			dao.insertPost(post);
		} catch (Exception e) {
			throw new RuntimeException(e);
		}

		return "push massage successfully";
	}

	@RequestMapping("/insertPostComment")
	@ResponseBody
	public String insertPostComment(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		//获取
		String openid = request.getParameter("openid");
		String post_id = request.getParameter("post_id");
		String content = request.getParameter("content");
		String studio = request.getParameter("studio");
		String mp3_url = request.getParameter("mp3_url");
		String type = request.getParameter("type");

		PostComment postComment = new PostComment();
		postComment.setOpenid(openid);
		postComment.setPost_id(post_id);
		postComment.setContent(content);
		postComment.setStudio(studio);
		postComment.setCreate_time(create_time);
		postComment.setType(type);
		postComment.setMp3_url(mp3_url);

		try {
			dao.insertPostComment(postComment);
		} catch (Exception e) {
			throw new RuntimeException(e);
		}

		return "push massage successfully";
	}

	@RequestMapping("/updatePostLike")
	@ResponseBody
	public String updatePostLike(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		//获取
		String openid = request.getParameter("openid");
		String post_id = request.getParameter("post_id");
		List<Message> messages = dao.getDetails(Integer.parseInt(post_id));
		Message message = messages.get(0);
		String studio = message.getStudio();
		String campus = message.getCampus();

		PostLike postLike = new PostLike();
		try {
			List<PostLike> postLikes = dao.getPostLikeByOpenid(post_id,openid);
			if(postLikes.size()>0){
				PostLike postLike_get = postLikes.get(0);
				String delete_status_get = postLike_get.getDelete_status();
				String delete_status = "1";
				if("1".equals(delete_status_get)){
					delete_status = "0";
				}
				dao.deletePostLike(post_id,openid,delete_status);
			}else{
				postLike.setPost_id(post_id);
				postLike.setOpenid(openid);
				postLike.setStudio(studio);
				postLike.setCreate_time(create_time);
				dao.insertPostLike(postLike);

				// 新用户自动注册
				List<User> users = dao.getUserByOpenid(openid);
				if(users.size() == 0){
					List<User> bosses = dao.getBossByStudioOnly(studio);
					User user = bosses.get(0);
					user.setStudio(studio);
					user.setCampus(campus);
					user.setOpenid(openid);
					user.setCreate_time(create_time);
					user.setRole("client");
					user.setUser_type("新用户");
					user.setStudent_name("no_name");
					user.setNick_name("微信用户");

					dao.insertUser(user);
				}
			}
		} catch (Exception e) {
			e.printStackTrace();
		}

		return "push massage successfully";
	}

	//	推送
	@RequestMapping("/bookkeeping")
	@ResponseBody
	public String bookkeeping(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		String studio = request.getParameter("studio");
		String mark = request.getParameter("mark");
		String type = request.getParameter("type");
		String amount = request.getParameter("amount");
		String openid = request.getParameter("openid");
		String student_name = request.getParameter("student_name");
		String content = request.getParameter("content");
		String phone_number = request.getParameter("phone_number");
		String class_target = request.getParameter("class_target");
		String uuids = request.getParameter("uuids").replace("\"","").replace("[","").replace("]","");
		List<User> list_user = dao.getUser(openid);
		String campus = list_user.get(0).getCampus();
		String nick_name = list_user.get(0).getNick_name();

		if("账本".equals(class_target)){
			Book book =new Book();
			book.setStudio(studio);
			book.setType(type);
			book.setMark(mark);
			book.setAmount(Float.parseFloat(amount));
			book.setCreate_time(create_time);
			book.setCampus(campus);

			try {
				dao.insertBook(book);
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		}

		return "push massage successfully";
	}

	@RequestMapping("/insertCommunicateRecord")
	@ResponseBody
	public String insertCommunicateRecord(HttpServletRequest request, HttpServletResponse response) {
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd 00:00:00");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		String openid = request.getParameter("openid");
		String student_name = request.getParameter("student_name");
		String phone_number = request.getParameter("phone_number");
		String teacher = request.getParameter("teacher");
		String content = request.getParameter("content");
		String uuids = request.getParameter("uuids").replace("\"","").replace("[","").replace("]","");
		String age = request.getParameter("age");
		String subject = request.getParameter("subject");
		String birthday = request.getParameter("birthday");

		try {
			List<User> users = dao.getUser(openid);
			User user = users.get(0);
			String studio = user.getStudio();
			String campus = user.getCampus();
			String nick_name = user.getNick_name();

			CommunicateRecord communicateRecord = new CommunicateRecord();
			communicateRecord.setStudio(studio);
			communicateRecord.setCampus(campus);
			communicateRecord.setStudent_name(student_name);
			communicateRecord.setContent(content);
			communicateRecord.setOpenid(openid);
			communicateRecord.setNick_name(nick_name);
			communicateRecord.setCreate_time(create_time);
			communicateRecord.setUuids(uuids);
			communicateRecord.setPhone_number(phone_number);
			communicateRecord.setTeacher(teacher);
			communicateRecord.setAge(age);
			communicateRecord.setSubject(subject);
			communicateRecord.setBirthday(birthday);
			communicateRecord.setMark("无");

			dao.insertCommunicateRecord(communicateRecord);
		} catch (Exception e) {
			throw new RuntimeException(e);
		}


		return "push massage successfully";
	}

	//	推送
	@RequestMapping("/insertSchedule")
	@ResponseBody
	public synchronized String insertSchedule(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd 00:00:00");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		// 获取ID
		String id = request.getParameter("id");
		// 获取日期
		String add_date = request.getParameter("add_date");
		// 获年龄段
		String age = request.getParameter("age");
		// 获取名字
		String student_name = request.getParameter("student_name");
		// 获取时间段
		String duration = request.getParameter("duration");
		if (duration == null || duration.isEmpty() || "undefined".equals(duration)){
			duration = "00:00-00:00";
		}

		String openid = request.getParameter("openid");
		List<User> list_users = dao.getUser(openid);
		User list_user = list_users.get(0);
		String campus = list_user.getCampus();
		int hours = list_user.getHours();

		// 获取学生类型
		String student_type = request.getParameter("student_type");

		String studio = request.getParameter("studio");

		String is_try = request.getParameter("is_try");
		List<Lesson> lessons = dao.getLessonLikeName(studio,student_name,campus);
		if(lessons.size( ) == 0){
			is_try = "1";
		}

		String weekofday = request.getParameter("weekofday");

		String class_number = request.getParameter("class_number");
		if(class_number == null || class_number.isEmpty() || "undefined".equals(class_number)){
			class_number = "无班号";
		}

		String subject = request.getParameter("subject");
		if(subject == null || subject.isEmpty() || "undefined".equals(subject)){
			subject = "美术";
		}

		Integer status = 1;
		Integer dayofweek = 0;


		if(weekofday.equals("星期1")){
			if("ordinary".equals(student_type)){
				add_date = "2022-05-02";
			}
			dayofweek = 1;
		}else if(weekofday.equals("星期2")){
			if("ordinary".equals(student_type)){
				add_date = "2022-05-03";
			}
			dayofweek = 2;
		}else if(weekofday.equals("星期3")){
			if("ordinary".equals(student_type)){
				add_date = "2022-05-04";
			}
			dayofweek = 3;
		}else if(weekofday.equals("星期4")){
			if("ordinary".equals(student_type)){
				add_date = "2022-05-05";
			}
			dayofweek = 4;
		}else if(weekofday.equals("星期5")){
			if("ordinary".equals(student_type)){
				add_date = "2022-05-06";
			}
			dayofweek = 5;
		}else if(weekofday.equals("星期6")){
			if("ordinary".equals(student_type)){
				add_date = "2022-05-07";
			}
			dayofweek = 6;
		}else if(weekofday.equals("星期7")){
			if("ordinary".equals(student_type)){
				add_date = "2022-05-08";
			}
			dayofweek = 7;
		}

		Schedule schedule =new Schedule();
		try {
			schedule.setAdd_date(add_date);
			schedule.setAge(age);
			schedule.setStudent_name(student_name);
			schedule.setDuration(duration);
			schedule.setCreate_time(create_time);
			schedule.setUpdate_time(create_time);
			schedule.setStudio(studio);
			schedule.setStudent_type(student_type);
			schedule.setStatus(status);
			schedule.setClass_number(class_number);
			schedule.setSubject(subject);
			schedule.setIs_try(Integer.parseInt(is_try));
			schedule.setCampus(campus);
			schedule.setHours(hours);
			schedule.setRemind(1);
			List<Schedule> check_schedule = dao.getScheduleCheck(add_date,duration,class_number,subject,studio,campus,student_name);
			if(check_schedule.size()==0){
				loginService.insertSchedule(schedule);
			}

			// 判断课表
			List<Arrangement> arrangement_list = dao.getArrangementByDate(studio,dayofweek.toString(),class_number,duration,subject,campus);
			if(arrangement_list.size() == 0 || "transferred".equals(student_type)){
				int is_repeat = 0;
				String repeat_week = "1,2,3,4,5,6,7";
				if("transferred".equals(student_type)){
					is_repeat = 1;
					repeat_week = dayofweek.toString();
				}
				Arrangement arrangement =new Arrangement();
				arrangement.setDayofweek(dayofweek.toString());
				arrangement.setClass_number(class_number);
				arrangement.setDuration(duration);
				arrangement.setLimits("0");
				arrangement.setStudio(studio);
				arrangement.setSubject(subject);
				arrangement.setCampus(campus);
				arrangement.setIs_repeat(is_repeat);
				arrangement.setHours(hours);
				arrangement.setRemind(1);
				arrangement.setRepeat_duration(add_date + "," + add_date);
				arrangement.setRepeat_week(repeat_week);
				arrangement.setClass_type(0);
				if(is_repeat == 1){
					List<Arrangement> arrangements = dao.getArrangementByRepeatDuration(studio,dayofweek.toString(),class_number,duration,subject,campus,add_date + "," + add_date);
					if(arrangements.size() == 0){
						List<Arrangement> arrangements1 = dao.getArrangementByClassOrdinary(studio,dayofweek.toString(),class_number,duration,subject,campus);
						List<Arrangement> arrangements2 = dao.getArrangementByClassRepeat(studio,class_number,duration,subject,campus);
						if(arrangements1.size() == 0 && arrangements2.size() == 0){
							loginService.insertArrangement(arrangement);
						}
					}
				}else{
					loginService.insertArrangement(arrangement);
				}

				// 判断选课
				String chooseLesson = "星期"+  dayofweek + "," + subject + "," + class_number + "," + duration ;
				List<User> users = dao.getUserByChooseLesson(chooseLesson,studio);
				if(users.size() == 0 && is_repeat == 0){
					String lesson = list_user.getLessons();
					String new_lesson = lesson + "|" + chooseLesson;
					list_user.setLessons(new_lesson);
					loginService.updateBossLessons(list_user);
				}
			}

			//预约
			if("星期8".equals(weekofday)){
				List<Arrangement> arrangements = dao.getArrangementById(studio,Integer.parseInt(id));
				Arrangement arrangement = arrangements.get(0);
				String dayofweek_get = arrangement.getDayofweek();
				// 先发家长
				sendBookSuccess(openid,duration,student_name,add_date,class_number);
				// 后发选课老师
				String chooseLesson = "星期"+  dayofweek_get + "," + subject + "," + class_number + "," + duration ;
				List<User> users = dao.getUserByChooseLesson(chooseLesson,studio);
				for(int j=0;j<users.size();j++){
					User user = users.get(j);
					String openid_get = user.getOpenid();
					sendBookSuccess(openid_get,duration,student_name,add_date,class_number);
				}

			}

		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	public String sendBookSuccess(String openid, String duration, String student_name,String remindDay,String class_number){
		String result = null;
		String url_send = null;
		String token = null;
		String tample6 ="{\"touser\":\"openid\",\"template_id\":\"MQMjxZmSoXPg2esFC0nJjL2D4wAmiZkF1mrdf76sDe4\",\"appid\":\"wxa3dc1d41d6fa8284\",\"data\":{\"thing3\":{\"value\": \"AA\"},\"time5\":{\"value\": \"time\"},\"thing7\":{\"value\": \"A1\"}},\"miniprogram\":{\"appid\":\"wxa3dc1d41d6fa8284\",\"pagepath\":\"/pages/index/index\"}}";

		try {
			token = loginService.getToken("MOMO_OFFICIAL");
			url_send = "https://api.weixin.qq.com/cgi-bin/message/template/send?access_token=" + token;
			List<User> users  = dao.getUser(openid);
			if(users.size()>0){
				User user = users.get(0);
				String official_openid = user.getOfficial_openid();
				String studio = user.getStudio();
				if(official_openid != null){
					String[] official_list = official_openid.split(",");
					for(int j=0;j<official_list.length;j++){
						String official_openid_get = official_list[j];
						JSONObject queryJson2 = JSONObject.parseObject(tample6);
						queryJson2.put("touser",official_openid_get);
						queryJson2.getJSONObject("data").getJSONObject("thing3").put("value",class_number);
						queryJson2.getJSONObject("data").getJSONObject("time5").put("value",remindDay + " " + duration.split("-")[0]);
						queryJson2.getJSONObject("data").getJSONObject("thing7").put("value", student_name);

						System.out.println("json2:" + queryJson2.toJSONString());
						result = HttpUtil.sendPostJson(url_send,queryJson2.toJSONString());
						System.out.printf("res22:" + result);
					}
				}
			}

		} catch (Exception e) {
			e.printStackTrace();
		}
		return result;
	}

	public String sendBookCancel(String openid, String duration, String student_name,String remindDay,String class_number){
		String result = null;
		String url_send = null;
		String token = null;
		String tample6 ="{\"touser\":\"openid\",\"template_id\":\"u3Of-LSXGe4IbV9h5MvA03XHunT6pxM26ljfUA6Nduo\",\"appid\":\"wxa3dc1d41d6fa8284\",\"data\":{\"thing3\":{\"value\": \"AA\"},\"time9\":{\"value\": \"time\"},\"thing2\":{\"value\": \"A1\"}},\"miniprogram\":{\"appid\":\"wxa3dc1d41d6fa8284\",\"pagepath\":\"/pages/index/index\"}}";

		try {
			token = loginService.getToken("MOMO_OFFICIAL");
			url_send = "https://api.weixin.qq.com/cgi-bin/message/template/send?access_token=" + token;
			List<User> users  = dao.getUser(openid);
			if(users.size()>0){
				User user = users.get(0);
				String official_openid = user.getOfficial_openid();
				String studio = user.getStudio();
				if(official_openid != null){
					String[] official_list = official_openid.split(",");
					for(int j=0;j<official_list.length;j++){
						String official_openid_get = official_list[j];
						JSONObject queryJson2 = JSONObject.parseObject(tample6);
						queryJson2.put("touser",official_openid_get);
						queryJson2.getJSONObject("data").getJSONObject("thing3").put("value",class_number);
						queryJson2.getJSONObject("data").getJSONObject("time9").put("value",remindDay + " " + duration.split("-")[0]);
						queryJson2.getJSONObject("data").getJSONObject("thing2").put("value", student_name);

						System.out.println("json2:" + queryJson2.toJSONString());
						result = HttpUtil.sendPostJson(url_send,queryJson2.toJSONString());
						System.out.printf("res22:" + result);
					}
				}
			}

		} catch (Exception e) {
			e.printStackTrace();
		}
		return result;
	}
	//	推送
	@RequestMapping("/insertGoodsList")
	@ResponseBody
	public String insertGoodsList(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		//获取商品名称
		String goods_name = request.getParameter("goods_name");
		//获取商品简介
		String goods_intro = request.getParameter("goods_intro");
		//获取商品价格
		String goods_price = request.getParameter("goods_price");

		String group_price = request.getParameter("group_price");

		String group_num = request.getParameter("group_num");

		String studio = request.getParameter("studio");

		String uuids = request.getParameter("uuids");

		String is_group = request.getParameter("is_group");

		String cut_step = request.getParameter("cut_step");

		String goods_type = request.getParameter("goods_type");

		String price_list = request.getParameter("price_list");

		String goods_id = request.getParameter("goods_id");
		if(goods_id == null || goods_id.isEmpty() || "undefined".equals(goods_id)){
			goods_id = "no_id";
		}

		String openid = request.getParameter("openid");
		List<User> list_user = dao.getUser(openid);
		String campus = list_user.get(0).getCampus();

		try {
			GoodsList goodsList =new GoodsList();
			goodsList.setGoods_name(goods_name);
			goodsList.setGoods_intro(goods_intro);
			goodsList.setGoods_price(Float.parseFloat(goods_price));
			goodsList.setGroup_price(Float.parseFloat(group_price));
			goodsList.setStudio(studio);
			goodsList.setCreate_time(create_time);
			goodsList.setCampus(campus);
			goodsList.setUuids(uuids);
			goodsList.setIs_group(Integer.parseInt(is_group));
			goodsList.setGroup_num(Integer.parseInt(group_num));
			goodsList.setCut_step(Float.parseFloat(cut_step));
			goodsList.setGoods_type(goods_type);
			goodsList.setGoods_id(goods_id);
			goodsList.setPrice_list(price_list);
			loginService.insertGoodsList(goodsList);

			// 录入商户
			List<Merchant> merchants = dao.getMerchant(studio,campus,Constants.appid);
			if(merchants.size() == 0){
				Merchant merchant = new Merchant();
				merchant.setType("商户平台");
				merchant.setAppid(Constants.appid);
				merchant.setSub_appid(Constants.appid);
				merchant.setOpenid(openid);
				merchant.setMchid(Constants.MCH_ID);
				merchant.setSub_mchid(Constants.MCH_ID);
				merchant.setCreate_time(create_time);
				merchant.setStudio(studio);
				merchant.setCampus(campus);
				dao.insertMerchant(merchant);
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}


	@RequestMapping("/updateGoodsLike")
	@ResponseBody
	public String updateGoodsLike(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		//获取商品id
		String goods_id = request.getParameter("goods_id");

		String openid = request.getParameter("openid");
		List<User> list_user = dao.getUser(openid);
		String campus = list_user.get(0).getCampus();
		String studio = list_user.get(0).getStudio();

		GoodsLike goodsLike =new GoodsLike();
		try {
			List<GoodsLike> goodsLikes = dao.getGoodsLike(goods_id,openid);
			if(goodsLikes.size()>0){
				GoodsLike goodslike = goodsLikes.get(0);
				String delete_status_get = goodslike.getDelete_status();
				String delete_status = "1";
				if("1".equals(delete_status_get)){
					delete_status = "0";
				}
				dao.deleteGoodsLike(goods_id,openid,delete_status);

			}else{
				goodsLike.setGoods_id(goods_id);
				goodsLike.setOpenid(openid);
				goodsLike.setStudio(studio);
				goodsLike.setCampus(campus);
				goodsLike.setCreate_time(create_time);

				dao.insertGoodsLike(goodsLike);
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}


	@RequestMapping("/insertGroupBuy")
	@ResponseBody
	public String insertGroupBuy(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		//获取商品名称
		String goods_name = request.getParameter("goods_name");
		//获取商品ID
		String goods_id = request.getParameter("goods_id");
		//获取商品价格
		String nick_name = request.getParameter("nick_name");

		String studio = request.getParameter("studio");

		String openid = request.getParameter("openid");

		GroupBuy groupBuy =new GroupBuy();
		try {
			groupBuy.setGoods_id(goods_id);
			groupBuy.setGoods_name(goods_name);
			groupBuy.setNick_name(nick_name);
			groupBuy.setOpenid(openid);
			groupBuy.setCreate_time(create_time);
			groupBuy.setStudio(studio);

			dao.insertGroupBuy(groupBuy);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	//	调课
	@RequestMapping("/udpateScheduleSingle")
	@ResponseBody
	public String udpateScheduleSingle(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd 00:00:00");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		String id = request.getParameter("id");

		String class_select = request.getParameter("class_select");
		String[] list_get = class_select.split(",");
		String weekofday = list_get[0];

		String add_date = null;
		if(weekofday.equals("星期1")){
			add_date = "2022-05-02";
		}else if(weekofday.equals("星期2")){
			add_date = "2022-05-03";
		}else if(weekofday.equals("星期3")){
			add_date = "2022-05-04";
		}else if(weekofday.equals("星期4")){
			add_date = "2022-05-05";
		}else if(weekofday.equals("星期5")){
			add_date = "2022-05-06";
		}else if(weekofday.equals("星期6")){
			add_date = "2022-05-07";
		}else if(weekofday.equals("星期7")){
			add_date = "2022-05-08";
		}

		String class_number = list_get[1];
		String duration = list_get[2];
		String subject = list_get[3];

		List<Schedule> schedules =dao.getScheduleById(Integer.parseInt(id));
		Schedule schedule = schedules.get(0);
		String student_name = schedule.getStudent_name();
		String studio = schedule.getStudio();
		String campus = schedule.getCampus();

		schedule.setAdd_date(add_date);
		schedule.setDuration(duration);
		schedule.setClass_number(class_number);
		schedule.setSubject(subject);
		schedule.setUpdate_time(create_time);

		List<Schedule> check_schedule = dao.getScheduleCheck(add_date,duration,class_number,subject,studio,campus,student_name);
		if(check_schedule.size()==0){
			dao.updateScheduleById(schedule);
		}else{
			return "学生已存在！";
		}

		return "调课成功！";
	}

	//排课
	@RequestMapping("/arrangeClass")
	@ResponseBody
	public String arrangeClass(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd 00:00:00");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		String add_date = null;
		String student_type = "ordinary";
		String is_try = "0";

		try {
			student_type = request.getParameter("student_type");
			if(student_type == null || student_type.isEmpty() || "undefined".equals(student_type)){
				student_type = "ordinary";
			}
			add_date = request.getParameter("add_date");
		} catch (Exception e) {
//			throw new RuntimeException(e);
		}

		String class_select = request.getParameter("class_select");
		String[] list_get = class_select.split(",");
		String weekofday = list_get[0];

		if("ordinary".equals(student_type)){
			if(weekofday.equals("星期1")){
				add_date = "2022-05-02";
			}else if(weekofday.equals("星期2")){
				add_date = "2022-05-03";
			}else if(weekofday.equals("星期3")){
				add_date = "2022-05-04";
			}else if(weekofday.equals("星期4")){
				add_date = "2022-05-05";
			}else if(weekofday.equals("星期5")){
				add_date = "2022-05-06";
			}else if(weekofday.equals("星期6")){
				add_date = "2022-05-07";
			}else if(weekofday.equals("星期7")){
				add_date = "2022-05-08";
			}
		}

		String class_number = list_get[1];
		String duration = list_get[2];
		String subject = list_get[3];
		try {
			is_try = list_get[4];
		} catch (Exception e) {
//			throw new RuntimeException(e);
		}

		String studio = request.getParameter("studio");

		String openid = request.getParameter("openid");
		List<User> list_user = dao.getUser(openid);
		String campus = list_user.get(0).getCampus();
		Integer hours = list_user.get(0).getHours();

		//获取名字
		String student_name = request.getParameter("student_name");

		String status =request.getParameter("status") ;
		if(status == null || status.isEmpty() || "undefined".equals(status)){
			status = "1";
		}

		// 获取提醒
		Integer remind = 1;
		try {
			List<Schedule> schedules = dao.getScheduleByDuration(add_date,duration,class_number,subject,studio,campus);
			if(schedules.size()>0){
				remind = schedules.get(0).getRemind();
				hours = schedules.get(0).getHours();
			}
		} catch (Exception e) {
//			throw new RuntimeException(e);
		}

		Schedule schedule =new Schedule();
		try {
			schedule.setAdd_date(add_date);
			schedule.setAge("3-6");
			schedule.setStudent_name(student_name);
			schedule.setDuration(duration);
			schedule.setCreate_time(create_time);
			schedule.setUpdate_time(create_time);
			schedule.setStudio(studio);
			schedule.setClass_number(class_number);
			schedule.setStudent_type(student_type);
			schedule.setStatus(Integer.parseInt(status));
			schedule.setSubject(subject);
			schedule.setCampus(campus);
			schedule.setRemind(remind);
			schedule.setIs_try(Integer.parseInt(is_try));
			schedule.setHours(hours);
			List<Schedule> check_schedule = dao.getScheduleCheck(add_date,duration,class_number,subject,studio,campus,student_name);
			if(check_schedule.size()==0){
				loginService.insertSchedule(schedule);
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}


	@RequestMapping("/insertUser")
	@ResponseBody
	public String insertUser(HttpServletRequest request, HttpServletResponse response){
		Calendar cal = Calendar.getInstance();
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		try {
			cal.setTime(df.parse(create_time));
		} catch (ParseException e) {
			e.printStackTrace();
		}
		cal.add(cal.DATE,30);
		String expired_time = df.format(cal.getTime());

		//获取手机
		String phone_number = request.getParameter("phone_number");
		if(phone_number == null || phone_number.isEmpty() || "undefined".equals(phone_number)){
			phone_number = "未录入";
		}

		//获取用户名
		String nick_name = request.getParameter("nick_name");
        if(nick_name == null || nick_name.isEmpty() || "undefined".equals(nick_name)){
            nick_name = "微信用户";
        }

		//获取工作室
		String studio = request.getParameter("studio");
		if(studio == null || studio.isEmpty() || "undefined".equals(studio)){
			studio = "请录入工作室";
		}

		//获取校区
		String campus = request.getParameter("campus");
		if(campus == null || campus.isEmpty() || "undefined".equals(campus)){
			campus = studio;
		}

		//获取学生名
		String student_name = request.getParameter("student_name");
		if(student_name == null || student_name.isEmpty() || "undefined".equals(student_name)){
			student_name = "no_name";
		}

        //获取 openid
		String openid = request.getParameter("openid");
		if(openid == null || openid.isEmpty() || "undefined".equals(openid)){
			openid = DigestUtils.md5Hex(nick_name + studio);
		}

		//获取代理人 openid
		String openid_qr = "noid";

		// 获取类别
		String type = request.getParameter("type");
		if(type == null || type.isEmpty() || "undefined".equals(type)){
			type = "0";
		}

		// 获取id
		String id = request.getParameter("id");
		if(id == null || id.isEmpty() || "undefined".equals(id)){
			id = "noid";
		}

		// is_open 表示是否发券
		Integer is_recommend =0;
		String my_openid ="";

		// 登陆码
		if("1".equals(type) || "5".equals(type)){
			List<User> users = dao.getUserById(id);
			User user = users.get(0);
			studio = user.getStudio();
			campus = user.getCampus();
			my_openid = user.getOpenid();
			is_recommend = user.getIs_recommend();
			if(is_recommend == 1){
				openid_qr = user.getOpenid();
			}
		}

		String member = "自由会员";
		// 邀请码
		if("2".equals(type)){
			List<User> users = dao.getUserById(id);
			User user = users.get(0);
			openid_qr = user.getOpenid();
			String member_get = user.getMember();
			if("钻石会员".equals(member_get)){
				member = member_get;
			}

			studio = "请录入工作室";
			campus = "请录入工作室";
		}

		// 绑定码
		if("3".equals(type)){
			List<Lesson> lessons =dao.getLessonById(id);
			Lesson lesson = lessons.get(0);
			studio = lesson.getStudio();
			campus = lesson.getCampus();
			student_name = lesson.getStudent_name();
			nick_name = student_name;
		}

		// 活动码
        if("4".equals(type)){
            List<GoodsList> goodsLists =dao.getGoodsListById(id);
            GoodsList goodsList = goodsLists.get(0);
            studio = goodsList.getStudio();
            campus = goodsList.getCampus();
        }

		//获取 avatarurl
		String avatarurl = request.getParameter("avatarurl");
		if(avatarurl == null || avatarurl.isEmpty() || "undefined".equals(avatarurl)){
			avatarurl = "fa8a634a-40c2-412a-9a95-2bd8d5ba5675.png";
		}

		List<User> list_send = dao.getUserSendTime(studio);
		String send_time = "12:00:00";
		Integer display = 1;
		Integer cover = 1;
		String remind_type = "统一提醒次日";
		Integer hours = 0;
		String comment_style = "self";

		if(list_send.size()>0){
			send_time = list_send.get(0).getSend_time();
			display = list_send.get(0).getDisplay();
			cover = list_send.get(0).getCover();
			remind_type = list_send.get(0).getRemind_type();
			hours = list_send.get(0).getHours();
			comment_style = list_send.get(0).getComment_style();
		}

		String gift_name = null;
		String gift_id = null;
		int send_type = 0;
		Integer amount = 0;
		List<GiftList> giftLists = dao.getGiftListByCouponType(studio,campus,2);
		if(giftLists.size()>0){
			// 默认取第一个作为转发所得优惠券
			GiftList giftList = giftLists.get(0);
			gift_name = giftList.getGift_name();
			gift_id	= giftList.getId();
			send_type = 1;
			amount = giftList.getAmount();
		}

		//插入礼物记录
		Gift gift = new Gift();
		gift.setGift_id(gift_id);
		gift.setGift_name(gift_name);
		gift.setGift_amount(1);
		gift.setCreate_time(create_time);
		gift.setExpired_time(expired_time);
		gift.setStudio(studio);
		gift.setCampus(campus);
		gift.setStatus(1);

		// 用户新增
		User user =new User();
		user.setNick_name(nick_name);
		user.setStudent_name(student_name);
		user.setOpenid(openid);
		user.setOpenid_qr(openid_qr);
		user.setCreate_time(create_time);
		user.setAvatarurl(avatarurl);
		user.setStudio(studio);
		user.setExpired_time(expired_time);
		user.setCampus(campus);
		user.setComment_style(comment_style);
		user.setSend_time(send_time);
		user.setDisplay(display);
		user.setCover(cover);
		user.setRemind_type(remind_type);
		user.setHours(hours);
		user.setPhone_number(phone_number);
		user.setMember(member);

		List<User> list= dao.getUser(openid);
		if(list.size()>0){
			String role_get = list.get(0).getRole();
            nick_name = list.get(0).getNick_name();
			user.setRole(role_get);
            user.setNick_name(nick_name);
			// 只更新工作室校区
			int res = loginService.updateUser(user);
			if(res > 0){
				String user_type_get = list.get(0).getUser_type();
				String phone_number_get = list.get(0).getPhone_number();
				String location = list.get(0).getLocation();
				user.setUser_type(user_type_get);
				user.setPhone_number(phone_number_get);
				user.setLocation(location);
				// 只针对客户
				if("client".equals(role_get)){
					if(!student_name.equals("no_name")){
						List<User> users = dao.getUserByStudentOpenid("no_name",studio,openid);
						if(users.size()>0){
							dao.updateUserStudent(student_name,"no_name",studio,campus,openid);
						}else{
							int update_res = dao.updateUserDelete(user);
							if(update_res==0 && openid.length() == 28 && studio.length() > 0){
								dao.insertUser(user);
							}
						}
					}
				}
			}
		}else{
			user.setUser_type("新用户");
			user.setRole("client");
			try {
				int update_res = dao.updateUserDelete(user);
				if(update_res==0 && openid.length() == 28 && studio.length() > 0){
					// 新增客户
					dao.insertUser(user);
					// 邀请者发券
					if("1".equals(type) && send_type == 1 && amount > 0){
						gift.setOpenid(my_openid);
						loginService.insertGift(gift);
					}
				}
			} catch (Exception e) {
				e.printStackTrace();
			}
		}

		return "push massage successfully";
	}

	@RequestMapping("/webInsertUser")
	@ResponseBody
	public String webInsertUser(HttpServletRequest request, HttpServletResponse response){
		Calendar cal = Calendar.getInstance();
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		try {
			cal.setTime(df.parse(create_time));
		} catch (ParseException e) {
			e.printStackTrace();
		}
		cal.add(cal.DATE,30);
		String expired_time = df.format(cal.getTime());

		//获取用户名
		String nick_name = request.getParameter("nick_name");

		String studio = request.getParameter("studio");

		String phone_number = request.getParameter("phone_number");

		String campus = request.getParameter("campus");

		//获取学生名
		String student_name = request.getParameter("student_name");

		//获取 openid
		String openid = request.getParameter("openid");
		if(openid == null || openid.isEmpty() || "undefined".equals(openid)){
			openid = DigestUtils.md5Hex(nick_name + studio + phone_number);
		}

		//获取 avatarurl
		String avatarurl = request.getParameter("avatarurl");
		if(avatarurl == null || avatarurl.isEmpty() || "undefined".equals(avatarurl)){
			avatarurl = "https://thirdwx.qlogo.cn/mmopen/vi_32/y667SLJ40Eic5fMnHdibjO4vLG7dmqgjeuwjQbRN5ZJj6uZfl06yA7P9wwl7oYjNRFzBzwcheZtK8zvkibyfamfBA/132";
		}

		List<User> list_send = dao.getUserSendTime(studio);
		String send_time = "12:00:00";
		Integer display = 1;
		Integer cover = 1;
		String remind_type = "统一提醒次日";
		Integer hours = 0;
		String comment_style = "public";

		if(list_send.size()>0){
			send_time = list_send.get(0).getSend_time();
			display = list_send.get(0).getDisplay();
			cover = list_send.get(0).getCover();
			remind_type = list_send.get(0).getRemind_type();
			hours = list_send.get(0).getHours();
			comment_style = list_send.get(0).getComment_style();
		}

		User user =new User();
		user.setNick_name(nick_name);
		user.setStudent_name(student_name);
		user.setOpenid(openid);
		user.setCreate_time(create_time);
		user.setAvatarurl(avatarurl);
		user.setStudio(studio);
		user.setExpired_time(expired_time);
		user.setCampus(campus);
		user.setComment_style(comment_style);
		user.setSend_time(send_time);
		user.setDisplay(display);
		user.setCover(cover);
		user.setRemind_type(remind_type);
		user.setHours(hours);
		user.setPhone_number(phone_number);
		user.setUser_type("新用户");
		user.setRole("client");
		String result = "新用户注册成功！";
		try {
			List<User> users = dao.getUserByNickStudioEq(phone_number,studio);
			if(users.size()>0){
				result = "电话号码已被注册！";
			}else {
				int update_res = dao.updateUserDelete(user);
				if(update_res==0 && studio.length() > 0){
					dao.insertUser(user);
				}
			}
		} catch (Exception e) {
			e.printStackTrace();
		}

		return result;
	}

	@RequestMapping("/updateRole")
	@ResponseBody
	public String updateRole(HttpServletRequest request, HttpServletResponse response){
		Calendar cal = Calendar.getInstance();
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		try {
			cal.setTime(df.parse(create_time));
		} catch (ParseException e) {
			e.printStackTrace();
		}

		//获取openid
		String openid = request.getParameter("openid");
		String role = request.getParameter("role");

		User user_get= dao.getUser(openid).get(0);
		String studio = user_get.getStudio();
		String theme = user_get.getTheme();
		String user_type = user_get.getUser_type();
		if("新用户".equals(user_type)){
			cal.add(cal.DATE,30);
		}
		String expired_time = df.format(cal.getTime());

		try {
			User user_boss = dao.getBossByStudio(studio).get(0);
			expired_time = user_boss.getExpired_time();
			theme = user_boss.getTheme();
		} catch (Exception e) {
//			throw new RuntimeException(e);
		}

        //获取用户类型
		user_type = "老用户";
		try {
			User user =new User();
			user.setOpenid(openid);
			user.setRole(role);
			user.setUser_type(user_type);
			user.setExpired_time(expired_time);
			user.setTheme(theme);
			loginService.updateUsertype(user);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	@RequestMapping("/updateAiType")
	@ResponseBody
	public String updateAiType(HttpServletRequest request, HttpServletResponse response){
		//获取openid
		String openid = request.getParameter("openid");
		String type = request.getParameter("type");
		try {
			List<User> users = dao.getUser(openid);
			int is_square_get = users.get(0).getIs_square();
			int is_teacher_get = users.get(0).getIs_teacher();
			if("AI".equals(type)){
				int is_square = 0;
				if(is_square_get == 0){
					is_square = 1;
				}
				dao.updateSquareByUser(openid,is_square);
			}else if("RC".equals(type)){
				int is_teacher = 0;
				if(is_teacher_get == 0){
					is_teacher = 1;
				}
				dao.updateTeacherByUser(openid,is_teacher);

			}

		} catch (Exception e) {
//			throw new RuntimeException(e);
		}
		return "push massage successfully";
	}

	@RequestMapping("/updateCampus")
	@ResponseBody
	public String updateCampus(HttpServletRequest request, HttpServletResponse response){
		//获取openid
		String openid_get = request.getParameter("openid");
		String campus = request.getParameter("campus");
		String type = request.getParameter("type");

		try {
			List<User> users = dao.getUserByOpenid(openid_get);
			User user = users.get(0);

			if("校区".equals(type)){
				user.setOpenid(openid_get);
				user.setCampus(campus);
				dao.updateUserByOpenid(user);
			}else if("学生名".equals(type)){
				String openid = openid_get.split("@")[0];
				String id = openid_get.split("@")[1];
				String[] student_list = campus.split(" ");
				if(student_list.length == 1){
					dao.updateUserStudentById(campus,id);
				}else if(student_list.length > 1){
					for(int i=0; i < student_list.length;i++){
						String name = student_list[i];
						if(i == 0){
							dao.updateUserStudentById(name,id);
						}else{
							user.setStudent_name(name);
							String studio = user.getStudio();
							int update_res = dao.updateUserDelete(user);
							if(update_res==0 && openid.length() == 28 && studio.length() > 0){
								dao.insertUser(user);
							}
						}
					}
				}

			}else if("工作室".equals(type)){
				user.setOpenid(openid_get);
				user.setStudio(campus);
				dao.updateUserByOpenid(user);
			}else if("电话".equals(type)){
				user.setPhone_number(campus);
				dao.updateUserByOpenid(user);
			}else if("新孩".equals(type)){
                String studio =user.getStudio();
                List<User> users1 = dao.getUserByStudentOpenid("no_name",studio,openid_get);
                if(users1.size()>0){
                    dao.updateUserStudentName(openid_get,campus);
                }else {
                    List<User> users2 = dao.getUserByStudentOpenid(campus,studio,openid_get);
                    if(users2.size()==0){
                        user.setStudent_name(campus);
                        int update_res = dao.updateUserDelete(user);
                        if(update_res==0 && openid_get.length() == 28 && studio.length() > 0){
                            dao.insertUser(user);
                        }
                    }
                }
            }else if("微信".equals(type)){
				user.setWechat_id(campus);
				dao.updateUserByOpenid(user);
			}else if("会员".equals(type)){
				dao.updateUserMemberByOpenid(openid_get,campus);
			}

		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	@RequestMapping("/updateStudio")
	@ResponseBody
	public String updateStudio(HttpServletRequest request, HttpServletResponse response){
		String openid = request.getParameter("openid");
		String content = request.getParameter("content");
        String type = request.getParameter("type");

		List<User> users = dao.getUserByOpenid(openid);
		User user = users.get(0);
		String studio = user.getStudio();
		String campus = user.getCampus();

		try {
            if("工作室".equals(type)){
                dao.updateUserStudio(studio,content);
                dao.updateLessonStudio(studio,content);
                dao.updateClassScheduleStudio(studio,content);
                dao.updateCommentStudio(studio,content);
                dao.updateScheduleArrangementStudio(studio,content);
                dao.updateSignUpRecordStudio(studio,content);
                dao.updateLeaveRecordStudio(studio,content);
				dao.updateLessonPackageStudio(studio,content);
				dao.updateCardStudio(studio,content);
				dao.updateCardRecordStudio(studio,content);
            }else if("校区".equals(type)){
                dao.updateUserCampusByStudio(studio,campus,content);
                dao.updateLessonCampusByStudio(studio,campus,content);
                dao.updateClassScheduleCampusByStudio(studio,campus,content);
                dao.updateCommentCampusByStudio(studio,campus,content);
                dao.updateScheduleArrangementCampusByStudio(studio,campus,content);
                dao.updateSignUpRecordCampusByStudio(studio,campus,content);
                dao.updateLeaveRecordCampusByStudio(studio,campus,content);
				dao.updateLessonPackageCampusByStudio(studio,campus,content);
				dao.updateCardCampusByStudio(studio,campus,content);
				dao.updateCardRecordCampusByStudio(studio,campus,content);
            }

		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	@RequestMapping("/updateSubject")
	@ResponseBody
	public String updateSubject(HttpServletRequest request, HttpServletResponse response){

		//获取openid
		String openid = request.getParameter("openid");
		String subjects = request.getParameter("subjects");

		//获取用户类型
		try {
			User user =new User();
			user.setOpenid(openid);
			user.setSubjects(subjects);
			dao.updateSubject(user);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	@RequestMapping("/updateTheme")
	@ResponseBody
	public String updateTheme(String theme, String openid){

		try {
			List<User> users= dao.getUser(openid);
			String studio = users.get(0).getStudio();
			dao.updateTheme(theme,studio);
		} catch (Exception e) {
			e.printStackTrace();
		}

		return "push massage successfully";
	}

	@RequestMapping("/updateCoinsByUser")
	@ResponseBody
	public String updateCoinsByUser(String coins, String openid){

		try {
			List<User> users = dao.getUserByOpenid(openid);
			User user = users.get(0);
			user.setCoins(Float.parseFloat(coins));
			dao.updateCoinsByUser(user);
		} catch (Exception e) {
			e.printStackTrace();
		}

		return "push massage successfully";
	}

	@RequestMapping("/updatVideoDisplay")
	@ResponseBody
	public String updatVideoDisplay(String studio,Integer display){
		try {
			dao.updatVideoDisplay(studio,display);
		} catch (Exception e) {
			e.printStackTrace();
		}

		return "push massage successfully";
	}

	@RequestMapping("/updatCoverDisplay")
	@ResponseBody
	public String updatCoverDisplay(String studio,Integer cover){
		try {
			dao.updatCoverDisplay(studio,cover);
		} catch (Exception e) {
			e.printStackTrace();
		}

		return "push massage successfully";
	}

	@RequestMapping("/updateIsOpen")
	@ResponseBody
	public String updateIsOpen(HttpServletRequest request, HttpServletResponse response){
		//获取openid
		String openid = request.getParameter("openid");
		String is_open = request.getParameter("is_open");
		String type = request.getParameter("type");

		try {
			List<User> users= dao.getUser(openid);
			User user = users.get(0);
			user.setIs_open(Integer.parseInt(is_open));

			if("全体".equals(type)){
				dao.updateIsOpen(user);
			} else if ("个人".equals(type)) {
				dao.updateIsOpenSingle(user);
			}

		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	@RequestMapping("/updateComentStyle")
	@ResponseBody
	public String updateComentStyle(HttpServletRequest request, HttpServletResponse response){
		//获取openid
		String openid = request.getParameter("openid");
		String studio = request.getParameter("studio");

		User user_get= dao.getUser(openid).get(0);
		String comment_style_get = user_get.getComment_style();

		//定义comment_style
		String comment_style = "public";
		if (comment_style_get.equals("public")){
			comment_style = "self";
		}

		try {
			User user =new User();
			user.setComment_style(comment_style);
			user.setStudio(studio);
			dao.updateComentStyle(user);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	@RequestMapping("/updateSendTime")
	@ResponseBody
	public String updateSendTime(HttpServletRequest request, HttpServletResponse response){
		//获取openid
		String openid = request.getParameter("openid");

		String studio = request.getParameter("studio");

		String remind_type = request.getParameter("remind_type");

		String value = request.getParameter("value");

		String id = request.getParameter("id");


		try {
			if("统一提醒次日".equals(remind_type) || "暂停上课提醒".equals(remind_type)){
				User user =new User();
				user.setSend_time(value);
				user.setStudio(studio);
				user.setRemind_type(remind_type);
				dao.updateSendTime(user);
			}else if("提前N小时提醒".equals(remind_type)){
				User user =new User();
				user.setHours(Integer.parseInt(value));
				user.setStudio(studio);
				user.setRemind_type(remind_type);
				dao.updateHours(user);
				dao.updateScheduleHours(studio,Integer.parseInt(value));
				dao.updateArrangementHours(studio,Integer.parseInt(value));
			}else if("单独提前".equals(remind_type)){
				dao.changeScheduleHours(id,Integer.parseInt(value));
			}
//			dao.updateClassSendStatusByStudio(studio,"2023-01-01");
//			loginService.produceClassRemindRedis(studio,"single");
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	@RequestMapping("/consumeLesson")
	@ResponseBody
	public String consumeLesson(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String update_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳
		//获取openid
		String openid = request.getParameter("openid");
		List<User> list_user = dao.getUser(openid);
		String campus = list_user.get(0).getCampus();
		String nick_name = list_user.get(0).getNick_name();
		String studio = request.getParameter("studio");
		String subject = request.getParameter("subject");
		String student_name = request.getParameter("student_name");
		String consume_lesson_amount = request.getParameter("consume_lesson_amount");
		String mark = request.getParameter("mark");
		String package_id = request.getParameter("package_id");
		if(package_id == null || package_id.isEmpty() || "undefined".equals(package_id)){
			package_id = "0";
		}
		String to_send = request.getParameter("to_send");
		if(to_send == null || to_send.isEmpty() || "undefined".equals(to_send)){
			to_send = "1";
		}
		// 添加课包id
		if ("0".equals(package_id)) {
			List<LessonPackage> lessonPackages = dao.getLessonPackage(student_name,studio,campus,subject);
			List<Lesson> lessons = dao.getLessonByNameSubject(student_name,studio,subject,campus);

			if(lessonPackages.size()>0 && "0".equals(package_id)){
				for (int i = 0; i < lessonPackages.size(); i++) {
					LessonPackage lessonPackage  = lessonPackages.get(i);
					String package_id_get = lessonPackage.getId();
					Float all_lesson = lessonPackage.getAll_lesson();
					Float give_lesson = lessonPackage.getGive_lesson();
					List<SignUp> signUps = dao.getSignUpByPackageId(studio,campus,package_id_get);
					Float package_sum = 0.0f;
					if(signUps.size()>0){
						for (int j = 0; j < signUps.size(); j++) {
							Float count = signUps.get(j).getCount();
							package_sum = package_sum + count;
						}
					}
					Float lesson_left = all_lesson + give_lesson - package_sum;
					if(lesson_left > 0){
						package_id = package_id_get;
						break;
					}
				}
			}

			if(lessons.size()>0 && "0".equals(package_id)) {
				Lesson lesson = lessons.get(0);
				String lesson_id = lesson.getId();
				String related_id = lesson.getRelated_id();
				String[] related_id_list = related_id.split(",");
				for (int i = 0; i < related_id_list.length; i++) {
					String id_get = related_id_list[i];
					if (id_get != null && id_get != "" && !lesson_id.equals(id_get) && id_get != "no_id") {
						List<Lesson> lessons_get = dao.getLessonById(id_get);
						if (lessons_get.size() > 0) {
							Lesson lesson_get = lessons_get.get(0);
							String student_name_get = lesson_get.getStudent_name();
							String subject_get = lesson_get.getSubject();
							List<LessonPackage> lessonPackages_get = dao.getLessonPackage(student_name_get, studio, campus, subject_get);
							if (lessonPackages_get.size() > 0) {
								for (int j = 0; j < lessonPackages_get.size(); j++) {
									LessonPackage lessonPackage  = lessonPackages_get.get(j);
									String package_id_get = lessonPackage.getId();
									Float all_lesson = lessonPackage.getAll_lesson();
									Float give_lesson = lessonPackage.getGive_lesson();
									List<SignUp> signUps = dao.getSignUpByPackageId(studio,campus,package_id_get);
									Float package_sum = 0.0f;
									if(signUps.size()>0){
										for (int k = 0; k < signUps.size(); k++) {
											Float count = signUps.get(k).getCount();
											package_sum = package_sum + count;
										}
									}
									Float lesson_left = all_lesson + give_lesson - package_sum;
									if(lesson_left > 0){
										package_id = package_id_get;
										break;
									}
								}
							}
						}
					}
				}
			}
		}


		String date_time = request.getParameter("date_time");
		if(date_time == null || date_time.isEmpty() || "undefined".equals(date_time)){
			date_time = update_time;
		}
		String duration = request.getParameter("duration");
		if(duration == null || duration.isEmpty() || "undefined".equals(duration)){
			duration = "00:00-00:00";
		}

		List<Lesson> lessons = dao.getLessonByNameSubject(student_name,studio,subject,campus);
		if(lessons.size()>0){
			Lesson lesson = lessons.get(0);
			Float total_amount = lesson.getTotal_amount();
			Float left_amount = lesson.getLeft_amount();
			if(consume_lesson_amount != null){
				left_amount = left_amount - Float.parseFloat(consume_lesson_amount);
			}
			Float minus = lesson.getMinus();
			Float coins = lesson.getCoins();
			Integer is_combine = lesson.getIs_combine();
			String my_id = lesson.getId();

			// 签到记录
			SignUp signUp = new SignUp();
			signUp.setStudent_name(student_name);
			signUp.setStudio(studio);
			signUp.setSign_time(update_time);
			signUp.setMark("划课_"+mark);
			signUp.setCount(Float.parseFloat(consume_lesson_amount));
			signUp.setSubject(subject);
			signUp.setTeacher(nick_name);
			signUp.setCreate_time(date_time);
			signUp.setDuration(duration);
			signUp.setClass_number("无班号");
			signUp.setPackage_id(package_id);
			signUp.setCampus(campus);
			signUp.setClass_id("0");
			int insert_res = loginService.insertSignUp(signUp);

			// 扣课时
			if(insert_res>0){
				Lesson lesson_in = new Lesson();
				lesson_in.setStudent_name(student_name);
				lesson_in.setStudio(studio);
				lesson_in.setSubject(subject);
				lesson_in.setCampus(campus);
				lesson_in.setLeft_amount(left_amount);
				lesson_in.setTotal_amount(total_amount);
				lesson_in.setMinus(minus);
				lesson_in.setCoins(coins);

				if(is_combine == 0){
					dao.consumeLesson(lesson_in);
				}else if (is_combine == 1){
					dao.updateLessonBoth(lesson_in);
				}
				try {
					// 判断是否关联并更新其他人的课时
					String related_id = lesson.getRelated_id();
					// 判定有关联
					if(!"no_id".equals(related_id)){
						String[] related_id_list = related_id.split(",");
						for(int j=0;j < related_id_list.length; j++){
							String id_get = related_id_list[j];
							if(id_get != null && id_get != "" && !my_id.equals(id_get)) {
								List<Lesson> lessons_get = dao.getLessonById(id_get);
								if(lessons_get.size()>0){
									Lesson lesson_get = lessons_get.get(0);
									String student_name_get = lesson_get.getStudent_name();
									String subject_get = lesson_get.getSubject();
									Float minus_get = lesson_get.getMinus();
									Float coins_get = lesson_get.getCoins();

									Lesson lesson_re = new Lesson();
									lesson_re.setStudent_name(student_name_get);
									lesson_re.setLeft_amount(left_amount);
									lesson_re.setTotal_amount(total_amount);
									lesson_re.setStudio(studio);
									lesson_re.setCampus(campus);
									lesson_re.setMinus(minus_get);
									lesson_re.setCoins(coins_get);
									lesson_re.setSubject(subject_get);

									dao.consumeLesson(lesson_re);
								}
							}
						}
					}
				} catch (NumberFormatException e) {
					throw new RuntimeException(e);
				}

				loginService.updateAddPoints(student_name,studio,Math.round(coins),subject,campus,"上课积分","上课积分");

				// 发送通知
				if("1".equals(to_send)) {
					List<User> users = dao.getUserByStudent(student_name, studio, campus);
					for (int i = 0; i < users.size(); i++) {
						User user = users.get(i);
						String subscription = user.getSubscription();
						String openid_get = user.getOpenid();

						// pwa
						if (subscription != null) {
							JSONObject payload = new JSONObject();
							payload.put("title", "划课成功");
							payload.put("message", "学生名:" + student_name + "\n本次扣课:" + consume_lesson_amount + "\n剩余课时:" + left_amount);
							String status = webPushService.sendNotification(subscription, Constants.publickey, Constants.privatekey, payload.toString());
							System.out.printf("status:" + status);
						}

						// 小程序
						sendConsumeLesson(openid_get, consume_lesson_amount, student_name, subject, date_time);
					}

					sendConsumeLesson(openid, consume_lesson_amount, student_name, subject, date_time);
				}
			}
		}

		return "push massage successfully";
	}

	@RequestMapping("/insertAlbum")
	@ResponseBody
	public String insertAlbum(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		String intro = request.getParameter("intro");
		String price = request.getParameter("price");
		String type = request.getParameter("type");
		String name = request.getParameter("name");
		String student_name = request.getParameter("student_name");
		String uuid = request.getParameter("uuid");
		String openid = request.getParameter("openid");
		List<User> users = dao.getUser(openid);
		String campus = users.get(0).getCampus();
		String studio = users.get(0).getStudio();

		try {
			Album album = new Album();
			album.setStudio(studio);
			album.setCampus(campus);
			album.setStudent_name(student_name);
			album.setUuid(uuid);
			album.setCreate_time(create_time);
			album.setType(type);
			album.setName(name);
			album.setIntro(intro);
			album.setPrice(Float.parseFloat(price));

			dao.insertAlbum(album);
		} catch (Exception e) {
//					e.printStackTrace();
		}

		return "push massage successfully";
	}

    @RequestMapping("/insertDashboard")
    @ResponseBody
    public String insertDashboard(HttpServletRequest request, HttpServletResponse response){
        SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
        String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

        String url = request.getParameter("url");
        String type = request.getParameter("type");
        String studio = request.getParameter("studio");

        try {
            Dashboard dashboard = new Dashboard();
            dashboard.setStudio(studio);
            dashboard.setUrl(url);
            dashboard.setType(type);
            dashboard.setCreate_time(create_time);

            dao.insertDashboard(dashboard);
        } catch (Exception e) {
//					e.printStackTrace();
        }

        return "push massage successfully";
    }

	@RequestMapping("/insertGiftList")
	@ResponseBody
	public String insertGiftList(HttpServletRequest request, HttpServletResponse response){
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		String gift_name = request.getParameter("gift_name");
		String uuids = request.getParameter("uuids");
		String coins = request.getParameter("coins");
		String price = request.getParameter("price");

		// 1 双发 2 单发
		String send_type = request.getParameter("send_type");
		// 1 礼品清单 2 登陆邀请 3 年卡季卡 4 蓝桃易物
		String coupon_type = request.getParameter("coupon_type");
		// 代金券 礼品券 年卡 季卡
		String type = request.getParameter("type");
		String openid = request.getParameter("openid");

		// 获取工作室
		String studio = null;
		String campus = null;
		if("4".equals(coupon_type)){
			List<RestaurantUser> restaurantUsers = dao.getRestaurantUserByOpenid(openid);
			RestaurantUser restaurantUser = restaurantUsers.get(0);
			studio = restaurantUser.getRestaurant();
			campus = restaurantUser.getRestaurant();
		}else{
			List<User> users = dao.getUser(openid);
			User user = users.get(0);
			studio = user.getStudio();
			campus = user.getCampus();
		}


		try {
			GiftList giftList = new GiftList();
			giftList.setGift_name(gift_name);
			giftList.setCreate_time(create_time);
			giftList.setStudio(studio);
			giftList.setCampus(campus);
			giftList.setUuids(uuids);
			giftList.setType(type);
			giftList.setPrice(Float.parseFloat(price));
			giftList.setCoins(Integer.parseInt(coins));
			giftList.setCoupon_type(Integer.parseInt(coupon_type));
			giftList.setSend_type(Integer.parseInt(send_type));

			dao.insertGiftList(giftList);
		} catch (Exception e) {
//					e.printStackTrace();
		}

		return "push massage successfully";
	}

	@RequestMapping("/lessonRefund")
	@ResponseBody
	public String lessonRefund(HttpServletRequest request, HttpServletResponse response) {

		// 获取工作室
		String id = request.getParameter("id");
		String openid = request.getParameter("openid");

		loginService.lessonRefund(id,openid);

		return "push massage successfully";

	}

	@RequestMapping("/updateLesson")
	@ResponseBody
	public String updateLesson(HttpServletRequest request, HttpServletResponse response){
		Calendar cal = Calendar.getInstance();
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳
		try {
			cal.setTime(df.parse(create_time));
		} catch (ParseException e) {
			e.printStackTrace();
		}

		// 获取工作室
		String studio = request.getParameter("studio");
		String openid = request.getParameter("openid");
		List<User> list_user = dao.getUser(openid);
		String campus = list_user.get(0).getCampus();
		String nick_name = list_user.get(0).getNick_name();

		//获取用户名
		String student_name = request.getParameter("student_name");

		//获取用户名
		String subject = request.getParameter("subject");

		//默认值必填 全科目
		String subject_new = request.getParameter("subject_new");

		// 发放开课礼物
		String gift_name = request.getParameter("gift_name");
		if (!gift_name.isEmpty()){
			Gift gift = new Gift();
			try {
				gift_name = request.getParameter("gift_name");
				if (!gift_name.equals("nobody")){
					String gift_amount = request.getParameter("gift_amount");
					String expired_days = request.getParameter("expired_days");
					cal.add(cal.DATE,Integer.parseInt(expired_days));
					String expired_time = df.format(cal.getTime());

					gift.setStudent_name(student_name);
					gift.setGift_name(gift_name);
					gift.setGift_amount(Integer.parseInt(gift_amount));
					gift.setCreate_time(create_time);
					gift.setExpired_time(expired_time);
					gift.setStudio(studio);
					gift.setCampus(campus);
					gift.setStatus(0);
					loginService.insertGift(gift);
					}
				} catch (Exception e) {
//					e.printStackTrace();
					logger.error("sent gift error");
				}
			}

		try {
			// 获取type
			String modify_type = request.getParameter("modify_type");

			String all_lesson = request.getParameter("all_lesson");
			if(all_lesson == null || all_lesson.isEmpty() || "undefined".equals(all_lesson)){
				all_lesson = "0";
			}
			String give_amount = request.getParameter("give_amount");
			if(give_amount == null || give_amount.isEmpty() || "undefined".equals(give_amount)){
				give_amount = "0";
			}
			String give_lesson = request.getParameter("give_lesson");
			if(give_lesson == null || give_lesson.isEmpty() || "undefined".equals(give_lesson)){
				give_lesson = "0";
			}
			String mark = request.getParameter("mark");
			String start_date = request.getParameter("start_date");
			if(start_date == null || start_date.isEmpty() || "undefined".equals(start_date)){
				start_date = create_time;
			}
			String end_date = request.getParameter("end_date");
			if(end_date == null || end_date.isEmpty() || "undefined".equals(end_date)){
				end_date = create_time;
			}

			//获取原价
			String total_money = request.getParameter("total_money");
			if(total_money == null || total_money.isEmpty() || "undefined".equals(total_money)){
				total_money = "0";
			}
			//获取折扣
			String discount_money = request.getParameter("discount_money");
			if(discount_money == null || discount_money.isEmpty() || "undefined".equals(discount_money)){
				discount_money = "0";
			}

			if("total_money".equals(modify_type)){
				dao.updateLessonTotalMoney(Float.valueOf(total_money),studio,student_name,campus,subject);
				return "push massage successfully";
			}

			if("discount_money".equals(modify_type)){
				dao.updateLessonDiscountMoney(Float.valueOf(discount_money),studio,student_name,campus,subject);
				return "push massage successfully";
			}

			String package_id = request.getParameter("package_id");
			if(package_id == null || package_id.isEmpty() || "undefined".equals(package_id)){
				package_id = "0";
			}

			// 获取单次积分
			String coins_amount_get_1 = request.getParameter("coins_amount");
			Float coins_amount_get = 0.0f;
			if (!coins_amount_get_1.isEmpty() && !"0".equals(coins_amount_get_1)){
				coins_amount_get = Float.valueOf(coins_amount_get_1);
			}else if ("0".equals(coins_amount_get_1) && "coins_modify_single".equals(modify_type)){
				Float coins = 0.0f;
				dao.updateLessonCoins(coins,studio,student_name,campus,subject);
			}

			// 获取单次扣课
			String minus_amount_get_1 = request.getParameter("minus_amount");
			Float minus_amount_get = 0.0f;
			if (!minus_amount_get_1.isEmpty() && !"0".equals(minus_amount_get_1)){
				minus_amount_get = Float.valueOf(minus_amount_get_1);
			}else if ("0".equals(minus_amount_get_1) && "minus_modify".equals(modify_type)){
				Float minus = 0.0f;
				dao.updateLessonMinus(minus,studio,student_name,campus,subject);
			}

			//获取总课时
			String total_amount_1 = request.getParameter("total_amount");

			Float total_amount = 0.0f;
			if (!total_amount_1.isEmpty() && !"0".equals(total_amount_1)){
				total_amount = Float.valueOf(total_amount_1);
			}else if ("0".equals(total_amount_1) && "total_modify".equals(modify_type)){
				total_amount = 0.0f;
				dao.updateLessonTotal(total_amount,studio,student_name,campus,subject);
			}

			//获取剩余课时
			String left_amount_get = request.getParameter("left_amount");

			Float left_amount = 0.0f;
			if(!left_amount_get.isEmpty() && !"0".equals(left_amount_get)){
				left_amount = Float.parseFloat(left_amount_get);
				if(left_amount < 0.0f){
					dao.updateLessonLeft(left_amount,studio,student_name,campus,subject);
				}
			}else if ("0".equals(left_amount_get) && "left_modify".equals(modify_type)){
				left_amount = 0.0f;
				dao.updateLessonLeft(left_amount,studio,student_name,campus,subject);
			}

			String m_type = request.getParameter("m_type");

			// 获取type
			String lessons_amount_1 = request.getParameter("lessons_amount");
			Float lessons_amount = 0.0f;
			if (!lessons_amount_1.isEmpty()){
				lessons_amount = Float.valueOf(lessons_amount_1);
			}

			String record_type = request.getParameter("record_type");

			//续课记录
			if(lessons_amount>0 && "add_lessons".equals(modify_type)){
				LessonPackage lessonPackage = new LessonPackage();
				lessonPackage.setStudent_name(student_name);
				lessonPackage.setMark(mark);
				lessonPackage.setStart_date(start_date);
				lessonPackage.setEnd_date(end_date);
				lessonPackage.setCampus(campus);
				lessonPackage.setStudio(studio);
				lessonPackage.setSubject(subject);
				lessonPackage.setCreate_time(create_time);
				lessonPackage.setNick_name(nick_name);
				if("0".equals(package_id)){
					if("合并".equals(record_type)){
						lessonPackage.setTotal_money(Float.parseFloat(total_money));
						lessonPackage.setDiscount_money(Float.parseFloat(discount_money));
						lessonPackage.setAll_lesson(Float.parseFloat(all_lesson));
						lessonPackage.setGive_lesson(Float.parseFloat(give_lesson));
						dao.insertLessonPackage(lessonPackage);

						// 欠费指定
						List<LessonPackage> lessonPackages = dao.getLessonPackageByStudentSubject(student_name,studio,campus,subject);
						LessonPackage lessonPackage1 = lessonPackages.get(0);
						String id = lessonPackage1.getId();
						Float all_lesson_get = lessonPackage1.getAll_lesson();
						Float given_lesson_get = lessonPackage1.getGive_lesson();
						Float lesson_sum = all_lesson_get + given_lesson_get;
						dao.updateSignUpPackageIdByStudent(Integer.parseInt(id),studio,campus,student_name,subject,Math.round(lesson_sum));
					}else if("分开".equals(record_type)){
						if(Float.parseFloat(all_lesson)>0){
							lessonPackage.setTotal_money(Float.parseFloat(total_money));
							lessonPackage.setDiscount_money(0.0f);
							lessonPackage.setAll_lesson(Float.parseFloat(all_lesson));
							lessonPackage.setGive_lesson(0.0f);
							dao.insertLessonPackage(lessonPackage);

							// 欠费指定
							List<LessonPackage> lessonPackages = dao.getLessonPackageByStudentSubject(student_name,studio,campus,subject);
							LessonPackage lessonPackage1 = lessonPackages.get(0);
							String id = lessonPackage1.getId();
							Float all_lesson_get = lessonPackage1.getAll_lesson();
							Float given_lesson_get = lessonPackage1.getGive_lesson();
							Float lesson_sum = all_lesson_get + given_lesson_get;
							dao.updateSignUpPackageIdByStudent(Integer.parseInt(id),studio,campus,student_name,subject,Math.round(lesson_sum));
						}
						if(Float.parseFloat(give_lesson)>0){
							lessonPackage.setTotal_money(0.0f);
							lessonPackage.setDiscount_money(Float.parseFloat(discount_money));
							lessonPackage.setAll_lesson(0.0f);
							lessonPackage.setGive_lesson(Float.parseFloat(give_lesson));
							dao.insertLessonPackage(lessonPackage);
						}
					}
				}else{
					List<LessonPackage> lessonPackages = dao.getLessonPackageById(Integer.parseInt(package_id));
					LessonPackage lessonPackage1 = lessonPackages.get(0);
					Float all_lesson_get = lessonPackage1.getAll_lesson();
					Float give_lesson_get = lessonPackage1.getGive_lesson();
					lessonPackage1.setAll_lesson(all_lesson_get + Float.parseFloat(all_lesson));
					lessonPackage1.setGive_lesson(give_lesson_get + Float.parseFloat(give_lesson));
					dao.updateLessonPackageDetail(lessonPackage1);
				}

				try {
					loginService.renewLessonRemind(student_name,studio,campus,subject,lessons_amount);
				} catch (Exception e) {
					throw new RuntimeException(e);
				}
			}

			Float minus_amount=0.0f;
			Float coins_amount=0.0f;
			List<Lesson> lessons_get = dao.getLessonByNameSubject(student_name,studio,subject,campus);
			if(!lessons_get.isEmpty()){
				// 获取单扣课
				minus_amount = lessons_get.get(0).getMinus();
				coins_amount = lessons_get.get(0).getCoins();
			}
			if(minus_amount_get != 0.0f){
				minus_amount = minus_amount_get;
			}
			if(coins_amount_get != 0.0f){
				coins_amount = coins_amount_get;
			}

			Lesson lesson =new Lesson();
			lesson.setStudent_name(student_name);
			lesson.setTotal_amount(total_amount);
			lesson.setLeft_amount(left_amount);
			lesson.setCreate_time(create_time);
			lesson.setStudio(studio);
			lesson.setCampus(campus);
			lesson.setMinus(minus_amount);
			lesson.setCoins(coins_amount);
			lesson.setSubject(subject);
			lesson.setTotal_money(Float.parseFloat(total_money));
			lesson.setDiscount_money(Float.parseFloat(discount_money));

			List<Lesson> lessons = dao.getLessonByNameSubject(student_name,studio,subject,campus);
			if(lessons.size()>0){
				if("coins_modify_all".equals(modify_type)){
					if("积分".equals(m_type)){
						dao.updateCoinsAll(coins_amount,studio,campus);
					}else if("单价".equals(m_type)){
						dao.updatePriceAll(coins_amount,studio,campus);
					}
				}else if("coins_modify_single".equals(modify_type)){
					if("积分".equals(m_type)){
						dao.updateCoinsByStudent(coins_amount,studio,campus,student_name,subject);
					}else if("单价".equals(m_type)){
						dao.updatePriceByStudent(coins_amount,studio,campus,student_name,subject);
					}
				}else {
					loginService.updateLesson(lesson,lessons_amount,0.0f,subject_new,campus);
				}

			}else {
				String phone_number = request.getParameter("phone_number");
				if(phone_number == null || phone_number.isEmpty() || "undefined".equals(phone_number)){
					phone_number = "未录入";
				}
				Integer point = 0;
				Float minus_amount_t = 1.0f;
				Float coins_amount_t = 0.0f;
				Float price = 0.0f;
				lesson.setPoints(point);
				lesson.setMinus(minus_amount_t);
				lesson.setCoins(coins_amount_t);
				lesson.setPrice(price);
				lesson.setTotal_amount(total_amount + Float.parseFloat(give_amount));
				lesson.setLeft_amount(left_amount + Float.parseFloat(give_amount));
				lesson.setPhone_number(phone_number);
                lesson.setPoint_status(0);
				loginService.insertLesson(lesson);

				LessonPackage lessonPackage = new LessonPackage();
				lessonPackage.setStudent_name(student_name);
				lessonPackage.setStart_date(start_date);
				lessonPackage.setEnd_date(end_date);
				lessonPackage.setCampus(campus);
				lessonPackage.setStudio(studio);
				lessonPackage.setSubject(subject);
				lessonPackage.setCreate_time(create_time);
				lessonPackage.setAll_lesson(total_amount);
				lessonPackage.setGive_lesson(Float.parseFloat(give_amount));
				lessonPackage.setTotal_money(Float.parseFloat(total_money));
				lessonPackage.setDiscount_money(Float.parseFloat(discount_money));
				lessonPackage.setMark("初次录入");
				lessonPackage.setNick_name(nick_name);
				dao.insertLessonPackage(lessonPackage);

				// 插入录前消课
				Float count = lesson.getTotal_amount() - lesson.getLeft_amount();
				if(count > 0.0f){
					SignUp signUp = new SignUp();
					signUp.setStudio(studio);
					signUp.setSign_time(create_time);
					signUp.setMark("录前消课");
					signUp.setCount(0.0f);
					signUp.setTeacher(nick_name);
					signUp.setCreate_time(create_time);
					signUp.setDuration("00:00:00");
					signUp.setClass_number("无班号");
					signUp.setCampus(campus);
					signUp.setStudent_name(student_name);
					signUp.setSubject(subject);
					List<SignUp> signUps_list = dao.getSignUpByBacth(student_name,studio,subject,campus);
					if(signUps_list.size()==0){
						signUp.setCount(count);
						signUp.setPackage_id("0");
						List<LessonPackage> packages = dao.getLessonPackage(student_name,studio,campus,subject);
						if(packages.size() > 0){
							String package_id_get = packages.get(0).getId();
							signUp.setPackage_id(package_id_get);
						}
						signUp.setClass_id("0");
						loginService.insertSignUp(signUp);
					}else{
						dao.updateSignUpByBacth(count,studio,student_name,subject,campus);
					}
				}
			}
		} catch (Exception e) {
			e.printStackTrace();
//			logger.error("update lesson error");
		}

		return "push massage successfully";
	}

	@RequestMapping("/sendGift")
	@ResponseBody
	public String sendGift(HttpServletRequest request, HttpServletResponse response){
		Calendar cal = Calendar.getInstance();
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳
		try {
			cal.setTime(df.parse(create_time));
		} catch (ParseException e) {
			e.printStackTrace();
		}

		String student_name = request.getParameter("student_name");
		String gift_id = request.getParameter("gift_id");
		String openid = request.getParameter("openid");
		List<User> list_user = dao.getUser(openid);
		String studio = list_user.get(0).getStudio();
		String campus = list_user.get(0).getCampus();
		String gift_name = request.getParameter("gift_name");
		String amount = request.getParameter("amount");
		String coins = request.getParameter("coins");
		String subject = request.getParameter("subject");
		String price = request.getParameter("price");
		if(price == null || price.isEmpty() || "undefined".equals(price)){
			price = "0";
		}

		String uuids = request.getParameter("uuids");
		if(uuids == null || uuids.isEmpty() || "undefined".equals(uuids)){
			uuids = "no_id";
		}

		String type = request.getParameter("type");
		if(type == null || type.isEmpty() || "undefined".equals(type)){
			type = "礼品";
		}

		cal.add(cal.DATE,100);
		String expired_time = df.format(cal.getTime());

		Gift gift = new Gift();
		gift.setPrice(Float.parseFloat(price));
		gift.setUuids(uuids);
		gift.setStudent_name(student_name);
		gift.setGift_name(gift_name);
		gift.setGift_amount(Integer.parseInt(amount));
		gift.setCreate_time(create_time);
		gift.setExpired_time(expired_time);
		gift.setStudio(studio);
		gift.setCampus(campus);
		gift.setStatus(0);
		gift.setGift_id(gift_id);
		gift.setOpenid(openid);
		gift.setType(type);
		loginService.insertGift(gift);
		loginService.updateAddPoints(student_name,studio,-Math.round(Float.parseFloat(coins)),subject,campus,gift_name+"_"+gift_id,"兑换积分");
		return "push massage successfully";
	}

	@RequestMapping("/updateLessonPoints")
	@ResponseBody
	public String updateLessonPoints(HttpServletRequest request, HttpServletResponse response){
		//获取用户名
		String student_name = request.getParameter("student_name");
		String studio = request.getParameter("studio");
		String points = request.getParameter("points");
		String subject = request.getParameter("subject");
		String mark = request.getParameter("mark");
		String type = request.getParameter("type");
		String openid = request.getParameter("openid");
		List<User> list_user = dao.getUser(openid);
		String campus = list_user.get(0).getCampus();

		Integer points_int = Integer.parseInt(points);
		if(subject==null){
			subject="美术";
		}

		if("minus".equals(type)){
			points_int = -points_int;
		}

		try {
			loginService.updateAddPoints(student_name,studio,points_int,subject,campus,mark,type);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	@RequestMapping("/updateLessonPointStatus")
	@ResponseBody
	public String updateLessonPointStatus(HttpServletRequest request, HttpServletResponse response){
		//获取用户名
		try {
			String studio = request.getParameter("studio");
			String openid = request.getParameter("openid");
			List<User> list_user = dao.getUser(openid);
			String campus = list_user.get(0).getCampus();
			List<Lesson> lessons = dao.getLesson(studio,campus);
			Lesson lesson = lessons.get(0);
			Integer point_status = lesson.getPoint_status();
			Integer new_status = 1;
			if(point_status == 1){
				new_status = 0;
			}
			dao.updateLessonPointStatus(studio,campus,new_status);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	@RequestMapping("/resetPoints")
	@ResponseBody
	public String resetPoints(HttpServletRequest request, HttpServletResponse response){
		//获取用户名
		String student_name = request.getParameter("student_name");
		String studio = request.getParameter("studio");
		String subject = request.getParameter("subject");
		String openid = request.getParameter("openid");
		List<User> list_user = dao.getUser(openid);
		String campus = list_user.get(0).getCampus();

		try {
			Lesson lesson = new Lesson();
			lesson.setStudent_name(student_name);
			lesson.setPoints(0);
			lesson.setStudio(studio);
			lesson.setSubject(subject);
			lesson.setCampus(campus);
			dao.updateLessonPoint(lesson);

			dao.deletePointsRecordByStudent(student_name,studio,campus,subject);

		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	@RequestMapping("/updateUserPay")
	@ResponseBody
	public String updateUserPay(HttpServletRequest request, HttpServletResponse response){
		Calendar cal = Calendar.getInstance();
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		//获取用户名
		String expired_time = request.getParameter("expired_time");
		String studio = request.getParameter("studio");

		List<User> list = dao.getBossByStudio(studio);
        String expire_time_get = list.get(0).getExpired_time();
		Long days = 0L;

		try {
			Date expired_time_dt = df.parse(expired_time);
			Date expire_time_get_dt = df.parse(expire_time_get);
			Long day2 = expired_time_dt.getTime();
			Long day1 = expire_time_get_dt.getTime();
			days = (day2 - day1)/(24*3600*1000);
		} catch (ParseException e) {
			throw new RuntimeException(e);
		}


		User user=new User();
		user.setExpired_time(expired_time);
		user.setStudio(studio);
		user.setCreate_time(create_time);
		user.setUser_type("老用户");
		user.setRole("boss");
		user.setDays(Math.toIntExact(days));

		try {
			dao.updateUserPayBoss(user);
			dao.updateUserPay(user);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	@RequestMapping("/updateLessonPackage")
	@ResponseBody
	public String updateLessonPackage(HttpServletRequest request, HttpServletResponse response){
		//获取用户名
		String id = request.getParameter("id");
		String content = request.getParameter("content");
		String type = request.getParameter("type");

		try {
			loginService.updateLessonPackage(id,content,type);
		} catch (Exception e) {
			throw new RuntimeException(e);
		}

		return "push massage successfully";
	}

	@RequestMapping("/updateSubscription")
	@ResponseBody
	public String updateSubscription(HttpServletRequest request, HttpServletResponse response){
		String openid = request.getParameter("openid");
		String subscription = request.getParameter("subscription");

		User user=new User();
		user.setOpenid(openid);
		user.setSubscription(subscription);

		try {
			dao.updateSubscription(user);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	@RequestMapping("/updateOpenid")
	@ResponseBody
	public String updateOpenid(HttpServletRequest request, HttpServletResponse response){
		String openid_old = request.getParameter("openid_old");
		String openid_new = request.getParameter("openid_new");

		try {
			if(openid_old != null && openid_new != null){
				List<User> users = dao.getUserByOpenid(openid_new);
				if(users.size()>0){
					String role = users.get(0).getRole();
					if("client".equals(role)){
                        dao.updateOpenidById(openid_old,openid_new);
					}
				}else {
					dao.updateOpenidById(openid_old,openid_new);
				}

			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	@RequestMapping("/updateUserIsPaid")
	@ResponseBody
	public String updateUserIsPaid(HttpServletRequest request, HttpServletResponse response){
		String openid = request.getParameter("openid");
		String cash_uuid = request.getParameter("cash_uuid");

		try {
			List<User> users = dao.getUserByOpenid(openid);
			int is_paid = users.get(0).getIs_paid();
			if(is_paid == 0){
				is_paid = 1;
				if("no_id".equals(cash_uuid)){
					cash_uuid = users.get(0).getCash_uuid();
				}
			}else {
				is_paid = 0;
				cash_uuid = users.get(0).getCash_uuid();
			}
			dao.updateUserIsPaid(openid,is_paid,cash_uuid);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	@RequestMapping("/updateUserMember")
	@ResponseBody
	public String updateUserMember(HttpServletRequest request, HttpServletResponse response){
		String studio = request.getParameter("studio");
		String member = request.getParameter("member");

		try {
			dao.updateUserMember(member,studio);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	@RequestMapping("/updateUserRegion")
	@ResponseBody
	public String updateUserRegion(HttpServletRequest request, HttpServletResponse response){
		String studio = request.getParameter("studio");
		String region = request.getParameter("region");

		try {
			dao.updateUserRegion(region,studio);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	@RequestMapping("/updateUserStudioCampus")
	@ResponseBody
	public String updateUserStudioCampus(HttpServletRequest request, HttpServletResponse response){
		String studio = request.getParameter("studio");
		String openid = request.getParameter("openid");

		try {
			List<User> users = dao.getUserByOpenid(openid);
			User user = users.get(0);

			user.setStudio(studio);
			user.setCampus(studio);
			dao.updateUserByOpenid(user);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	@RequestMapping("/updateBossLessons")
	@ResponseBody
	public String updateBossLessons(HttpServletRequest request, HttpServletResponse response){
		Calendar cal = Calendar.getInstance();
		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");//设置日期格式
		String create_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		//获取用户名
		String inputdefault = request.getParameter("inputdefault");
		String openid = request.getParameter("openid");
		String chooselesson = request.getParameter("chooselesson");

		try {
			User user_get= dao.getUser(openid).get(0);
			String lessons = user_get.getLessons();
			HashSet<String> hs = new HashSet<>();
			if(lessons != null){
				String[] list_1 =lessons.split("\\|");
				List<String> list_2 = Arrays.asList(list_1);
				for(String lesson :list_2){
					if(!inputdefault.equals(lesson)){
						hs.add(lesson);
					}
				}
				if(chooselesson.equals("未选")){
					for (String i : hs){
						inputdefault = inputdefault + "|" + i;
					}

				}else if(chooselesson.equals("已选")){
					inputdefault = "1";
					for (String i : hs){
						inputdefault = inputdefault + "|" + i;
					}
					if(inputdefault.length()>2){
						inputdefault =inputdefault.substring(2);
					}else {
						inputdefault=null;
					}

				}

			}

			User user=new User();
			user.setOpenid(openid);
			user.setLessons(inputdefault);
			loginService.updateBossLessons(user);
		} catch (Exception e) {
			e.printStackTrace();
		}

		return "push massage successfully";
	}


	@RequestMapping("/updateCoinsByStudio")
	@ResponseBody
	public String updateCoinsByStudio(HttpServletRequest request, HttpServletResponse response){
        SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd");//设置日期格式
        String now_time = df.format(new Date());// new Date()为获取当前系统时间，也可使用当前时间戳

		//获取用户名
		String studio = request.getParameter("studio");
		String openid = request.getParameter("openid");
		String number = request.getParameter("number");
		String type = request.getParameter("type");
		Float number_in = Float.parseFloat(number);

		try {
			loginService.updateCoinsByStudio(studio,openid,number_in,type);
		} catch (Exception e) {
			e.printStackTrace();
		}

		return "push massage successfully";
	}

	@RequestMapping("/minusReadTimesByOpenid")
	@ResponseBody
	public String minusReadTimesByOpenid(HttpServletRequest request, HttpServletResponse response){
		//获取用户名
		String openid = request.getParameter("openid");
		String video_id = request.getParameter("video_id");

		try {
			List<User> users = dao.getUserByOpenid(openid);
			Float  read_times = users.get(0).getRead_times();
			if (read_times == null) {
				read_times = 0.0f;
			}

			Float new_read_times = read_times - 1.0f;
			dao.updateReadTimesByOpenid(openid,new_read_times);

			List<Message> messages = dao.getDetails(Integer.parseInt(video_id));
			Integer views = messages.get(0).getViews() + 15;
			dao.updateVideoViewsById(video_id,views);

		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	@RequestMapping("/updateVideoViewsById")
	@ResponseBody
	public String updateVideoViewsById(HttpServletRequest request, HttpServletResponse response){
		//获取用户名
		String id = request.getParameter("id");
		String openid = request.getParameter("openid");

		try {
			List<Message> messages = dao.getDetails(Integer.parseInt(id));
			Message message = messages.get(0);
			String student_name = message.getStudent_name();
			Integer views = message.getViews();
			List<User> users = dao.getUserByOpenid(openid);
			for(int i=0;i<users.size();i++){
				User user = users.get(i);
				String student_get = user.getStudent_name();
				if(student_name.equals(student_get)){
					dao.updateVideoViewsById(id,views + 1);
				}
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	@RequestMapping("/updateStudentName")
	@ResponseBody
	public String updateStudentName(HttpServletRequest request, HttpServletResponse response){
		//获取用户名
		String student_name_new = request.getParameter("student_name_new");
		String student_name = request.getParameter("student_name");
		String studio = request.getParameter("studio");
		String openid = request.getParameter("openid");
		String subject = request.getParameter("subject");
		List<User> list_user = dao.getUser(openid);
		String campus = list_user.get(0).getCampus();

		try {
			dao.updateScheduleName(student_name_new,student_name,studio,campus,subject);
			dao.updateCommentName(student_name_new,student_name,studio,campus,subject);
			dao.updateGiftRecordName(student_name_new,student_name,studio,campus,subject);
			dao.updateLessonName(student_name_new,student_name,studio,campus,subject);
			dao.updateSignUpRecordName(student_name_new,student_name,studio,campus,subject);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	@RequestMapping("/updateGift")
	@ResponseBody
	public String updateGift(HttpServletRequest request, HttpServletResponse response){
		//获取用户名
		String id = request.getParameter("id");
        String content = request.getParameter("content");
		String type = request.getParameter("type");
		try {
			List<Gift> gifts = dao.getGiftById(id);
			Gift gift = gifts.get(0);
			if("状态".equals(type)){
				gift.setStatus(Integer.parseInt(content));
			} else if ("发放时间".equals(type)) {
				gift.setCreate_time(content);
			}else if ("过期时间".equals(type)) {
				gift.setExpired_time(content);
			}
			dao.updateGift(gift);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	@RequestMapping("/cancelSignUp")
	@ResponseBody
	public String cancelSignUp(HttpServletRequest request, HttpServletResponse response){
		//获取用户名

		String id = request.getParameter("id");
		String role = request.getParameter("role");
		String studio = request.getParameter("studio");
		String openid = request.getParameter("openid");
		String student_name = request.getParameter("student_name");
		String count = request.getParameter("count");
		String subject = request.getParameter("subject");

		try {
			List<User> users = dao.getUser(openid);
			User user = users.get(0);
			studio = user.getStudio();
			String campus = user.getCampus();

			loginService.deleteSignUpRecord(Integer.parseInt(id),role,studio,openid);
			loginService.updateMinusLesson(student_name,studio,-Float.parseFloat(count),subject,campus);

			List<Lesson> lessons = dao.getLessonByNameSubject(student_name, studio,subject,campus);
			Float coins = lessons.get(0).getCoins();
			loginService.updateAddPoints(student_name,studio,-Math.round(coins),subject,campus,"取消签到","取消签到");
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "push massage successfully";
	}

	@RequestMapping("/sendSubscription")
	@ResponseBody
	public String sendSubscription(String subscription,String publickey,String privatekey,String payload){

		try {
			logger.info("开始...");
			String status = webPushService.sendNotification(subscription,publickey,privatekey,payload);
			logger.info("status: " + status);
			return status;
		} catch (Exception e) {
			e.printStackTrace();
			return "something is wrong";
		}
	}
}
	
	


