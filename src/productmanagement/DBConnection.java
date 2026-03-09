/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package productmanagement;

import java.sql.Connection;
import java.sql.DriverManager;

public class DBConnection {
    public static Connection connect(){
        Connection con = null;
        try{
            Class.forName("com.mysql.cj.jdbc.Driver");
            con = DriverManager.getConnection(
                    "jdbc:mysql://localhost:3306/shopdb",
                    "root",
                    ""
            );
            System.out.println("Database Connected!");
        }catch (Exception e){
            System.out.println("Connection failed: " + e.getMessage());
            e.printStackTrace();
        }
        return con;
    }
}
