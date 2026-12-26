package com.peachice.whitedragon;

public final class NotificationRedactionTest{
    static void expect(boolean b){if(!b)throw new AssertionError("notification redaction");}
    public static void main(String[] args){
        expect(NotificationRedaction.preview("Download complete","Ready","progress",false).contains("Download complete"));
        expect(!NotificationRedaction.preview("验证码","123456","status",false).contains("123456"));
        expect(!NotificationRedaction.preview("验证码","123456","status",false).contains("验证码"));
        expect(NotificationRedaction.preview("Alice","Secret message","msg",false).contains("已隐藏"));
        expect(NotificationRedaction.preview("Alice","Secret message","social",false).contains("已隐藏"));
        expect(NotificationRedaction.preview("Alice","Secret message",null,true).contains("已隐藏"));
        expect(NotificationRedaction.preview("Alert","OTP: 1234","status",false).contains("已隐藏"));
        expect(NotificationRedaction.preview("Keep","test@example.com","status",false).contains("地址已隐藏"));
        expect(!NotificationRedaction.preview("Keep","555-123-4567","status",false).contains("555"));
        expect(!NotificationRedaction.preview("Keep","https://example.com/path","status",false).contains("example.com"));
        expect(!NotificationRedaction.preview("Keep","123456","status",false).contains("123456"));
        expect(NotificationRedaction.preview("Keep","支付成功","status",false).contains("已隐藏"));
        StringBuilder longTitle=new StringBuilder();for(int i=0;i<1000;i++)longTitle.append("龙");
        expect(NotificationRedaction.preview(longTitle.toString(),"",null,false).length()<=80);
        System.out.println("NotificationRedactionTest: 13 private/sensitive category, OTP, address and size-bound cases passed.");
    }
}
