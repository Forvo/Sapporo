package com.sb.stimulation;

import java.io.*;
import javax.servlet.ServletException;
import javax.servlet.http.*;
import javax.servlet.annotation.*;

@WebServlet("/main")
public class MainC extends HttpServlet {


    public void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException, ServletException {

        request.setAttribute("content", "home.jsp");
        request.getRequestDispatcher("/UserInfo/userInfo.jsp").forward(request,response);

    }


}